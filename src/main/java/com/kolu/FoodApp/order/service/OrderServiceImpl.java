package com.kolu.FoodApp.order.service;


import com.kolu.FoodApp.auth_users.entity.User;
import com.kolu.FoodApp.auth_users.repository.UserRepository;
import com.kolu.FoodApp.carts.Service.CartService;
import com.kolu.FoodApp.carts.entity.Cart;
import com.kolu.FoodApp.carts.entity.CartItem;
import com.kolu.FoodApp.carts.repository.CartRepository;
import com.kolu.FoodApp.enums.OrderStatus;
import com.kolu.FoodApp.enums.PaymentStatus;
import com.kolu.FoodApp.exception.NotFoundException;
import com.kolu.FoodApp.order.dto.OrderDTO;
import com.kolu.FoodApp.order.dto.OrderItemDTO;
import com.kolu.FoodApp.order.entity.Order;
import com.kolu.FoodApp.order.entity.OrderItem;
import com.kolu.FoodApp.order.repository.OrderRepository;
import com.kolu.FoodApp.order.repository.OrderItemRepository;
import com.kolu.FoodApp.response.Response;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.TemplateEngine;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderServiceImpl implements OrderService {
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final UserRepository userRepository;
    private final ModelMapper modelMapper;
    private final TemplateEngine templateEngine;
    private final CartRepository cartRepository;
    private final CartService cartService;

    @Override
    @Transactional
    public Response<?> placeOrderFromCart(Long userId) {
        log.info("Đã trong ham đặt hàng");
        //TODO: lấy user sau
        User customer = userRepository.findById(userId).orElseThrow(() -> new RuntimeException("User not found"));
        String deliveryAddress = customer.getAddress();
        if(deliveryAddress == null || deliveryAddress.isEmpty()){
            throw new NotFoundException("Khong tìm thấy địa chỉ giao hàng cho người dùng với ID: " + userId);
        }
        Cart cart = cartRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy giỏ hàng cho người dùng với ID: " + userId));

        List<CartItem> cartItems = cart.getCartItems();
        if(cartItems.isEmpty()){
            throw new NotFoundException("Giỏ hàng trống cho người dùng với ID: " + userId);
        }
        List<OrderItem> orderItems = cartItems.stream().map(cartItem -> OrderItem.builder().menu(cartItem.getMenu()).pricePerUnit(cartItem.getPricePerUnit()).quantity(cartItem.getQuantity()).subtotal(cartItem.getSubTotal()).build()).toList();
        BigDecimal totalAmount = BigDecimal.ZERO;
        for(CartItem cartItem : cartItems){
            BigDecimal subTotal = cartItem.getSubTotal();
            totalAmount =  totalAmount.add(subTotal);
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

        cartService.clearCart(userId);
        log.info("Đặt hàng thành công cho người dùng với ID: " + userId);
        return Response.builder().statusCode(HttpStatus.OK.value()).message("Đặt hàng thành công vui long thanh toán bằng đường link gửi trong email").build();
    }
    @Override
    public Response<OrderDTO> getOrderById(Long id, Long userId){
        log.info("Đã vào hàm lấy đơn hàng theo ID");
        User currentUser = userRepository.findById(userId).orElseThrow(()->new NotFoundException("Không tìm thấy tài khoản"));
        Order order = orderRepository.findById(id).orElseThrow(()->new NotFoundException("Không tìm thấy đơn hàng"));
        OrderDTO orderDTO = modelMapper.map(order, OrderDTO.class);
        return Response.<OrderDTO>builder().statusCode(HttpStatus.OK.value()).message("Lấy đơn hàng thành công").data(orderDTO).build();
    }
    @Override
    public Response<Page<OrderDTO>> getAllOrders(OrderStatus orderStatus, int page, int size){
        log.info("Đã vaò hàm lấy tất cả đơn hàng");
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        Page<Order> orderPage;

        if(orderStatus != null){
            orderPage = orderRepository.findByOrderStatus(orderStatus, pageable);
        }else {
            orderPage = orderRepository.findAll(pageable);
        }
        Page<OrderDTO> orderDTOPage = orderPage.map(order -> {
            OrderDTO dto = modelMapper.map(order, OrderDTO.class);
            //TODO: set review dto = null
            return dto;
        });
        return Response.<Page<OrderDTO>>builder().statusCode(HttpStatus.OK.value()).message("Lấy tất cả đơn hàng thành công").data(orderDTOPage).build();
    }

    @Override
    public Response<List<OrderDTO>> getOrdersOfUser() {
        log.info("Đã vào hàm lấy tất cả đơn hàng của người dùng");
        User currentUser = userRepository.findById(1L).orElseThrow(()->new NotFoundException("Không tìm thấy tài khoản"));
        List<Order> orders = orderRepository.findByUserOrderByOrderDateDesc(currentUser);
        List<OrderDTO> orderDTOs = orders.stream().map(order -> {
            OrderDTO dto = modelMapper.map(order, OrderDTO.class);
            //TODO: set review dto = null, and user dto = null
            return dto;
        }).toList();
        return Response.<List<OrderDTO>>builder().statusCode(HttpStatus.OK.value()).message("Lấy tất cả đơn hàng của người dùng thành công").data(orderDTOs).build();
    }
    @Override
    public Response<OrderItemDTO> getOrderItemById(Long orderItemId){
        log.info("Đã vào hàm lấy chi tiết đơn hàng theo ID");
        OrderItem orderItem = orderItemRepository.findById(orderItemId).orElseThrow(()->new NotFoundException("Không tìm thấy chi tiết đơn hàng"));
        OrderItemDTO orderItemDTO = modelMapper.map(orderItem, OrderItemDTO.class);
        return Response.<OrderItemDTO>builder().statusCode(HttpStatus.OK.value()).message("Lấy chi tiết đơn hàng thành công").data(orderItemDTO).build();
    }
    @Override
    public Response<OrderDTO> updateOrderStatus(OrderDTO orderDTO){
        log.info("Đã vào hàm cập nhật trạng thái đơn hàng");
        if(orderDTO.getOrderStatus() == null){
            throw new NotFoundException("Trạng thái đơn hàng không được để trống");
        }
        Order order = orderRepository.findById(orderDTO.getId()).orElseThrow(()->new NotFoundException("Không tìm thấy đơn hàng"));
        order.setOrderStatus(orderDTO.getOrderStatus());
        orderRepository.save(order);
        return Response.<OrderDTO>builder().statusCode(HttpStatus.OK.value()).message("Cập nhật trạng thái đơn hàng thành công").data(orderDTO).build();
    }
    @Override
    public Response<Long> countUniqueCustomers() {
        log.info("Đã vào hàm đếm số lượng khách hàng duy nhất đã đặt hàng");
        long count = orderRepository.countDistinctUsers();
        return Response.<Long>builder().statusCode(HttpStatus.OK.value()).message("Đếm số lượng khách hàng duy nhất thành công").data(count).build();
    }

}
