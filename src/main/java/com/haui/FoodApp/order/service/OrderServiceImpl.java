package com.haui.FoodApp.order.service;

import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.auth_users.repository.UserRepository;
import com.haui.FoodApp.carts.entity.Cart;
import com.haui.FoodApp.carts.entity.CartItem;
import com.haui.FoodApp.carts.repository.CartRepository;
import com.haui.FoodApp.enums.OrderStatus;
import com.haui.FoodApp.enums.PaymentStatus;
import com.haui.FoodApp.exception.BadRequestException;
import com.haui.FoodApp.exception.ConflictException;
import com.haui.FoodApp.exception.NotFoundException;
import com.haui.FoodApp.order.dto.OrderDTO;
import com.haui.FoodApp.order.dto.OrderItemDTO;
import com.haui.FoodApp.order.dto.UpdateOrderStatusRequest;
import com.haui.FoodApp.order.entity.Order;
import com.haui.FoodApp.order.entity.OrderItem;
import com.haui.FoodApp.order.repository.OrderRepository;
import com.haui.FoodApp.order.repository.OrderItemRepository;
import com.haui.FoodApp.response.Response;
import com.haui.FoodApp.role.entity.Role;
import com.haui.FoodApp.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class OrderServiceImpl implements OrderService {
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ModelMapper modelMapper;
    private final CartRepository cartRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;

    @Override
    @Transactional
    @PreAuthorize("hasAuthority('USER')")
    public Response<OrderDTO> placeOrderFromCart() {
        // Cùng thứ tự khóa với thêm món để không đặt hai lần từ một giỏ.
        Long userId = currentUserService.getCurrentUserId();
        User customer = userRepository.findForUpdateById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Cần đăng nhập lại"));
        String deliveryAddress = customer.getAddress();
        if (deliveryAddress == null || deliveryAddress.isBlank()) {
            throw new NotFoundException("Không tìm thấy địa chỉ giao hàng");
        }

        Cart cart = cartRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy giỏ hàng"));
        List<CartItem> cartItems = cart.getCartItems();
        if (cartItems.isEmpty()) {
            throw new BadRequestException("Giỏ hàng trống");
        }

        // PostgreSQL cấp thời điểm đặt hàng qua @CreationTimestamp trên Order.
        List<OrderItem> orderItems = cartItems.stream().map(cartItem -> {
            int quantity = cartItem.getQuantity();
            BigDecimal pricePerUnit = cartItem.getPricePerUnit();
            if (quantity <= 0 || pricePerUnit == null || pricePerUnit.signum() < 0) {
                throw new BadRequestException("Số lượng hoặc đơn giá trong giỏ hàng không hợp lệ");
            }
            return OrderItem.builder()
                    .menu(cartItem.getMenu())
                    .pricePerUnit(pricePerUnit)
                    .quantity(quantity)
                    .subtotal(pricePerUnit.multiply(BigDecimal.valueOf(quantity)))
                    .build();
        }).collect(Collectors.toCollection(ArrayList::new));

        BigDecimal totalAmount = BigDecimal.ZERO;
        for (OrderItem orderItem : orderItems) {
            totalAmount = totalAmount.add(orderItem.getSubtotal());
        }
        Order order = Order.builder()
                .user(customer)
                .totalAmount(totalAmount)
                .orderStatus(OrderStatus.INITIALIZED)
                .paymentStatus(PaymentStatus.PENDING)
                .orderItems(orderItems)
                .build();
        for (OrderItem orderItem : orderItems) {
            orderItem.setOrder(order);
        }
        Order savedOrder = orderRepository.saveAndFlush(order);
        cartItems.clear();
        cartRepository.flush();

        OrderDTO orderDTO = modelMapper.map(savedOrder, OrderDTO.class);
        orderDTO.setUser(null);
        log.info("Đã tạo đơn hàng, orderId={}, cartId={}", savedOrder.getId(), cart.getId());

        return Response.<OrderDTO>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Đặt hàng thành công, vui lòng thanh toán")
                .data(orderDTO)
                .build();
    }

    @Override
    public Response<OrderDTO> getOrderById(Long id) {
        User user = currentUserService.getCurrentUser();
        Optional<Order> result = isAdmin(user)
                ? orderRepository.findById(id)
                : orderRepository.findByIdAndUser_Id(id, user.getId());
        Order order = result.orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng"));

        return Response.<OrderDTO>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Lấy đơn hàng thành công")
                .data(modelMapper.map(order, OrderDTO.class))
                .build();
    }

    @Override
    @PreAuthorize("hasAuthority('ADMIN')")
    public Response<Page<OrderDTO>> getAllOrders(OrderStatus orderStatus, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException("Số trang phải từ 0 và kích thước trang phải từ 1 đến 100");
        }

        // Lọc và phân trang tại database trước khi chuyển sang DTO.
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        Page<Order> orderPage;

        if (orderStatus != null) {
            orderPage = orderRepository.findByOrderStatus(orderStatus, pageable);
        } else {
            orderPage = orderRepository.findAll(pageable);
        }
        Page<OrderDTO> orderDTOPage = orderPage.map(order -> modelMapper.map(order, OrderDTO.class));
        return Response.<Page<OrderDTO>>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Lấy tất cả đơn hàng thành công")
                .data(orderDTOPage)
                .build();
    }

    @Override
    public Response<List<OrderDTO>> getOrdersOfUser() {
        User currentUser = currentUserService.getCurrentUser();
        List<Order> orders = orderRepository.findByUserOrderByOrderDateDesc(currentUser);
        List<OrderDTO> orderDTOs = orders.stream().map(order -> {
            OrderDTO dto = modelMapper.map(order, OrderDTO.class);
            dto.setUser(null);
            return dto;
        }).toList();

        return Response.<List<OrderDTO>>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Lấy tất cả đơn hàng của người dùng thành công")
                .data(orderDTOs)
                .build();
    }

    @Override
    public Response<OrderItemDTO> getOrderItemById(Long orderItemId) {
        // Quyền của dòng món phụ thuộc vào chủ đơn hàng cha.
        User user = currentUserService.getCurrentUser();
        Optional<OrderItem> result = isAdmin(user)
                ? orderItemRepository.findById(orderItemId)
                : orderItemRepository.findByIdAndOrder_User_Id(orderItemId, user.getId());
        OrderItem orderItem = result.orElseThrow(() -> new NotFoundException("Không tìm thấy chi tiết đơn hàng"));

        return Response.<OrderItemDTO>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Lấy chi tiết đơn hàng thành công")
                .data(modelMapper.map(orderItem, OrderItemDTO.class))
                .build();
    }

    @Override
    @PreAuthorize("hasAuthority('ADMIN')")
    @Transactional
    public Response<OrderDTO> updateOrderStatus(UpdateOrderStatusRequest request) {
        Long id = request.getId();
        OrderStatus next = request.getOrderStatus();
        if (id == null || id <= 0 || next == null) {
            throw new BadRequestException("Mã hoặc trạng thái đơn hàng không hợp lệ");
        }

        // Kiểm tra trạng thái sau khi khóa để hai quản trị viên không ghi đè nhau.
        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng"));
        OrderStatus current = order.getOrderStatus();
        if (current != next) {
            if (!canTransition(current, next)) {
                throw new ConflictException("Không thể chuyển trạng thái đơn hàng từ " + current + " sang " + next);
            }
            order.setOrderStatus(next);
            order = orderRepository.save(order);
            log.info("Đổi trạng thái đơn hàng, orderId={}, từ {} sang {}", id, current, next);
        }

        return Response.<OrderDTO>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Cập nhật trạng thái đơn hàng thành công")
                .data(modelMapper.map(order, OrderDTO.class))
                .build();
    }

    @Override
    @PreAuthorize("hasAuthority('ADMIN')")
    public Response<Long> countUniqueCustomers() {
        long count = orderRepository.countDistinctUsers();

        return Response.<Long>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Đếm số lượng khách hàng duy nhất thành công")
                .data(count)
                .build();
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
