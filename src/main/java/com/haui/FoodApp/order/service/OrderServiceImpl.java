package com.haui.FoodApp.order.service;


import com.haui.FoodApp.security.CurrentUserService;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import com.haui.FoodApp.exception.BadRequestException;
import com.haui.FoodApp.order.dto.UpdateOrderStatusRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import com.haui.FoodApp.exception.ConflictException;
import com.haui.FoodApp.role.entity.Role;
import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.auth_users.repository.UserRepository;
import com.haui.FoodApp.carts.Service.CartService;
import com.haui.FoodApp.carts.entity.Cart;
import com.haui.FoodApp.carts.entity.CartItem;
import com.haui.FoodApp.carts.repository.CartRepository;
import com.haui.FoodApp.email_notification.dto.NotificationDTO;
import com.haui.FoodApp.email_notification.service.NotificationService;
import com.haui.FoodApp.enums.NotificationType;
import com.haui.FoodApp.enums.OrderStatus;
import com.haui.FoodApp.enums.PaymentStatus;
import com.haui.FoodApp.exception.NotFoundException;
import com.haui.FoodApp.order.dto.OrderDTO;
import com.haui.FoodApp.order.dto.OrderItemDTO;
import com.haui.FoodApp.order.entity.Order;
import com.haui.FoodApp.order.entity.OrderItem;
import com.haui.FoodApp.order.repository.OrderRepository;
import com.haui.FoodApp.order.repository.OrderItemRepository;
import com.haui.FoodApp.response.Response;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.math.BigDecimal;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class OrderServiceImpl implements OrderService {
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final UserRepository userRepository;
    private final ModelMapper modelMapper;
    private final CartRepository cartRepository;
    private final CartService cartService;
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final TemplateEngine templateEngine;

    @Value("${base.payment.link:}")
    private String basePaymentLink;

    @Override
    @Transactional
    @PreAuthorize("hasAuthority('USER')")
    public Response<OrderDTO> placeOrderFromCart() {
        log.info("Đã vào hàm đặt hàng");
        Long userId = currentUserService.getCurrentUserId();
        User customer = userRepository.findForUpdateById(userId).filter(User::isActive)
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Cần đăng nhập lại"));
        String deliveryAddress = customer.getAddress();
        if(deliveryAddress == null || deliveryAddress.isBlank()){
            throw new NotFoundException("Khong tìm thấy địa chỉ giao hàng cho người dùng với ID: " + userId);
        }
        Cart cart = cartRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy giỏ hàng cho người dùng với ID: " + userId));

        List<CartItem> cartItems = cart.getCartItems();
        if(cartItems.isEmpty()){
            throw new BadRequestException("Giỏ hàng trống cho người dùng với ID: " + userId);
        }
        List<OrderItem> orderItems = cartItems.stream().map(cartItem -> {
            BigDecimal price = cartItem.getPricePerUnit();
            int quantity = cartItem.getQuantity();
            if(quantity <= 0 || price == null || price.signum() < 0){
                throw new BadRequestException("Số lượng hoặc đơn giá trong giỏ hàng không hợp lệ");
            }
            return OrderItem.builder().menu(cartItem.getMenu()).pricePerUnit(price).quantity(quantity)
                    .subtotal(price.multiply(BigDecimal.valueOf(quantity))).build();
        }).toList();
        BigDecimal totalAmount = BigDecimal.ZERO;
        for(OrderItem orderItem : orderItems){
            BigDecimal subTotal = orderItem.getSubtotal();
            totalAmount = totalAmount.add(subTotal);
        }
        Order order = Order.builder()
                .user(customer)
                .totalAmount(totalAmount)
                .orderStatus(OrderStatus.INITIALIZED)
                .paymentStatus(PaymentStatus.PENDING).build();
        Order savedOrder = orderRepository.save(order);
        for(OrderItem orderItem: orderItems){
            orderItem.setOrder(savedOrder);
        }
        savedOrder.setOrderItems(orderItemRepository.saveAll(orderItems));

        OrderDTO orderDTO = modelMapper.map(savedOrder, OrderDTO.class);

        orderDTO.setUser(null);
        cartService.clearCart();
        log.info("Đặt hàng thành công cho người dùng với ID: " + userId);

        sendOrderConfirmationEmail(customer, orderDTO);

        return Response.<OrderDTO>builder().statusCode(HttpStatus.OK.value()).message("Đặt hàng thành công, vui lòng thanh toán").data(orderDTO).build();
    }
    @Override
    public Response<OrderDTO> getOrderById(Long id){
        log.info("Đã vào hàm lấy đơn hàng theo ID");
        User currentUser = currentUserService.getCurrentUser();
        Order order = (isAdmin(currentUser) ? orderRepository.findById(id)
                : orderRepository.findByIdAndUser_Id(id, currentUser.getId()))
                .orElseThrow(()->new NotFoundException("Không tìm thấy đơn hàng"));
        OrderDTO orderDTO = modelMapper.map(order, OrderDTO.class);
        return Response.<OrderDTO>builder().statusCode(HttpStatus.OK.value()).message("Lấy đơn hàng thành công").data(orderDTO).build();
    }
    @Override
    @PreAuthorize("hasAuthority('ADMIN')")
    public Response<Page<OrderDTO>> getAllOrders(OrderStatus orderStatus, int page, int size){
        log.info("Đã vaò hàm lấy tất cả đơn hàng");
        if(page < 0 || size < 1 || size > 100){
            throw new BadRequestException("Số trang phải từ 0 và kích thước trang phải từ 1 đến 100");
        }
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        Page<Order> orderPage;

        if(orderStatus != null){
            orderPage = orderRepository.findByOrderStatus(orderStatus, pageable);
        }else {
            orderPage = orderRepository.findAll(pageable);
        }
        Page<OrderDTO> orderDTOPage = orderPage.map(order -> {
            OrderDTO dto = modelMapper.map(order, OrderDTO.class);
            return dto;
        });
        return Response.<Page<OrderDTO>>builder().statusCode(HttpStatus.OK.value()).message("Lấy tất cả đơn hàng thành công").data(orderDTOPage).build();
    }

    @Override
    public Response<List<OrderDTO>> getOrdersOfUser() {
        log.info("Đã vào hàm lấy tất cả đơn hàng của người dùng");
        User currentUser = currentUserService.getCurrentUser();
        List<Order> orders = orderRepository.findByUserOrderByOrderDateDesc(currentUser);
        List<OrderDTO> orderDTOs = orders.stream().map(order -> {
            OrderDTO dto = modelMapper.map(order, OrderDTO.class);
            dto.setUser(null);
            return dto;
        }).toList();
        return Response.<List<OrderDTO>>builder().statusCode(HttpStatus.OK.value()).message("Lấy tất cả đơn hàng của người dùng thành công").data(orderDTOs).build();
    }
    @Override
    public Response<OrderItemDTO> getOrderItemById(Long orderItemId){
        log.info("Đã vào hàm lấy chi tiết đơn hàng theo ID");
        User currentUser = currentUserService.getCurrentUser();
        OrderItem orderItem = (isAdmin(currentUser) ? orderItemRepository.findById(orderItemId)
                : orderItemRepository.findByIdAndOrder_User_Id(orderItemId, currentUser.getId()))
                .orElseThrow(()->new NotFoundException("Không tìm thấy chi tiết đơn hàng"));
        OrderItemDTO orderItemDTO = modelMapper.map(orderItem, OrderItemDTO.class);
        return Response.<OrderItemDTO>builder().statusCode(HttpStatus.OK.value()).message("Lấy chi tiết đơn hàng thành công").data(orderItemDTO).build();
    }
    @Override
    @PreAuthorize("hasAuthority('ADMIN')")
    @Transactional
    public Response<OrderDTO> updateOrderStatus(UpdateOrderStatusRequest orderDTO){
        log.info("Đã vào hàm cập nhật trạng thái đơn hàng");
        if(orderDTO.getId() == null || orderDTO.getId() <= 0 || orderDTO.getOrderStatus() == null){
            throw new BadRequestException("Mã hoặc trạng thái đơn hàng không hợp lệ");
        }
        Order order = orderRepository.findByIdForUpdate(orderDTO.getId()).orElseThrow(()->new NotFoundException("Không tìm thấy đơn hàng"));
        if(order.getOrderStatus() != orderDTO.getOrderStatus()){
            if(!canTransition(order.getOrderStatus(), orderDTO.getOrderStatus())){
                throw new ConflictException("Không thể chuyển trạng thái đơn hàng từ " + order.getOrderStatus() + " sang " + orderDTO.getOrderStatus());
            }
            order.setOrderStatus(orderDTO.getOrderStatus());
            orderRepository.save(order);
        }
        return Response.<OrderDTO>builder().statusCode(HttpStatus.OK.value()).message("Cập nhật trạng thái đơn hàng thành công").data(modelMapper.map(order, OrderDTO.class)).build();
    }
    @Override
    @PreAuthorize("hasAuthority('ADMIN')")
    public Response<Long> countUniqueCustomers() {
        log.info("Đã vào hàm đếm số lượng khách hàng duy nhất đã đặt hàng");
        long count = orderRepository.countDistinctUsers();
        return Response.<Long>builder().statusCode(HttpStatus.OK.value()).message("Đếm số lượng khách hàng duy nhất thành công").data(count).build();
    }

    private void sendOrderConfirmationEmail(User customer, OrderDTO orderDTO) {
        Context context = new Context();
        context.setVariable("customerName", customer.getName());
        context.setVariable("orderId", orderDTO.getId());
        context.setVariable("orderDate", orderDTO.getOrderDate() == null ? ""
                : orderDTO.getOrderDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
        context.setVariable("deliveryAddress", customer.getAddress());
        context.setVariable("totalItems", orderDTO.getOrderItems().size());
        context.setVariable("orderItems", orderDTO.getOrderItems());
        context.setVariable("totalAmount", orderDTO.getTotalAmount());
        context.setVariable("paymentLink", basePaymentLink.replaceAll("/+$", "")
                + "/orders/" + orderDTO.getId());
        context.setVariable("currentYear", Year.now().getValue());

        String htmlContent = templateEngine.process("order-confirmation", context);

        notificationService.sendNotification(
                NotificationDTO.builder()
                        .recipient(customer.getEmail())
                        .subject("Xác nhận đơn hàng #" + orderDTO.getId())
                        .body(htmlContent)
                        .isHtml(true)
                        .type(NotificationType.EMAIL)
                        .build());
    }

    private boolean isAdmin(User user) {
        for (Role role : user.getRoles()) {
            if ("ADMIN".equals(role.getRole())) {
                return true;
            }
        }
        return false;
    }

    private boolean canTransition(OrderStatus current, OrderStatus next) {
        return switch (current) {
            case INITIALIZED -> next == OrderStatus.CONFIRMED || next == OrderStatus.CANCELLED;
            case CONFIRMED -> next == OrderStatus.ON_THE_WAY || next == OrderStatus.CANCELLED;
            case ON_THE_WAY -> next == OrderStatus.DELIVERED;
            case DELIVERED, CANCELLED, FAILED -> false;
        };
    }
}
