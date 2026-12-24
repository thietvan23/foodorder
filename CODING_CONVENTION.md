# Quy ước lập trình FoodApp

Các lần phát triển tiếp theo phải tuân thủ tài liệu này. Khi bổ sung nghiệp vụ, đối chiếu với `OrderController`, `OrderService`, `OrderServiceImpl`, `CartController`, `CartService` và `CartServiceImpl` trước khi viết mã.

## Cấu trúc

- Giữ package gốc `com.haui.FoodApp`, Java 21 và cấu trúc phân hệ hiện có. Giữ nguyên cả cách viết hoa của các package cũ như `carts.Service` và `menu.Repository`.
- Trong từng phân hệ, đặt mã vào `controller`, `service`, `repository`, `entity` và `dto`. Đặt interface và lớp triển khai `...ServiceImpl` cùng package. Đặt các DTO của Auth và User trực tiếp trong `auth_users.dto`.
- Tái sử dụng `config`, `security`, `exception` và `response`. Không tách thêm các tầng mapper, facade, helper, adapter, usecase hoặc package request/response riêng cho DTO.
- Kiểm tra mã và dependency hiện có trước khi tạo lớp mới. Dùng một cơ chế xác thực JWT duy nhất.

## Luồng xử lý HTTP

1. Controller dùng `@RestController`, `@RequiredArgsConstructor`, `@RequestMapping`. Chỉ nhận tham số, kiểm tra `@Valid`, gọi service và trả `ResponseEntity<Response<T>>`. Không truy cập repository, mã hóa mật khẩu, tạo JWT hoặc bắt lỗi nghiệp vụ ở đây.
2. Service nghiệp vụ là interface trả `Response<T>` từ `response.Response`. Dùng DTO cụ thể cho dữ liệu. Không thay thế bằng Object, Map hoặc một lớp bao phản hồi khác. Các thành phần hạ tầng như `JwtService` và `CurrentUserService` trả kiểu dữ liệu chuyên biệt.
3. Lớp triển khai dùng `@Service`, `@RequiredArgsConstructor`, `@Slf4j`, dependency `private final` và `@Override`. Dùng `@Transactional` cho thao tác ghi và `@Transactional(readOnly = true)` cho truy vấn khi phù hợp. Hoàn thành ánh xạ DTO trong transaction khi có quan hệ lazy.
4. Tạo entity và response bằng builder. Dùng `HttpStatus` và bảo đảm mã HTTP khớp `statusCode`. Với đăng ký trả 201, dùng `ResponseEntity.status(response.getStatusCode()).body(response)`.
5. Repository kế thừa `JpaRepository`. Ưu tiên phương thức truy vấn theo tên. Dùng JPQL hay SQL trực tiếp khi cần, ví dụ truy vấn khóa theo chủ sở hữu. Giữ nghiệp vụ ở service.

## Dữ liệu và bảo mật

- Đối chiếu entity với `khaddo_fooddb.sql`. PostgreSQL dùng `GenerationType.IDENTITY` cho khóa tự sinh. Giữ quan hệ, cascade và cấu trúc bảng nếu yêu cầu không thay đổi chúng. Dùng `ddl-auto=validate`.
- Không dùng Lombok `@Data` cho entity có quan hệ hai chiều. Không để mật khẩu, token hoặc khóa bí mật xuất hiện trong log, `toString()` hay thông báo lỗi.
- Dùng DTO riêng cho từng request. Kiểm tra bằng Bean Validation. Chỉ ánh xạ trường được phép ghi. Quyền, ID người dùng và trạng thái kích hoạt do server quyết định.
- Dùng `ModelMapperConfig` cho chuyển đổi entity sang DTO. Bỏ qua mật khẩu khi ánh xạ, giữ `WRITE_ONLY` khi tuần tự hóa và chuyển rõ ràng từng `Role` thành tên quyền. Không trả entity trực tiếp.
- Chuẩn hóa email bằng `strip()` và `Locale.ROOT`. Không thay đổi chuỗi mật khẩu. Kiểm tra giới hạn 72 byte UTF-8 của BCrypt. Phân biệt vi phạm khóa duy nhất của email với các lỗi database khác.
- Dùng `CurrentUserService.getCurrentUserId()` hoặc `getCurrentUser()`. Kiểm tra quyền sở hữu trong service và truy vấn dữ liệu. Không dùng ID cố định hoặc tin vào `userId` từ client.
- Khai báo quyền theo đường dẫn và HTTP method trong `config.SecurityConfig`. Dùng `hasAuthority("USER")`, `hasAuthority("ADMIN")` hoặc `authenticated()` đúng nghiệp vụ. Mặc định từ chối API chưa khai báo. Kiểm tra lại quyền và trạng thái tài khoản mỗi lần dùng JWT.
- Đọc các giá trị nhạy cảm từ biến môi trường. Không bật profile `mock-payment` trên schema chỉ chấp nhận VNPAY.

## Lỗi, định dạng và kiểm thử

- Dùng `BadRequestException`, `NotFoundException`, `ConflictException` và `GlobalExceptionHandler`. Lỗi xác thực và phân quyền ở filter dùng `JwtAuthenticationEntryPoint` và `CustomAccessDeniedHandler`. Trả 400, 401, 403, 404, 409 hoặc 500 phù hợp. Không tiết lộ email có tồn tại khi đăng nhập thất bại.
- Mỗi class nằm trong một tệp Java, thụt 4 dấu cách, import rõ tên, mỗi câu lệnh một dòng. Viết đầy đủ thân phương thức. Đặt tên biến rõ nghĩa và ưu tiên kiểu cụ thể. Dùng log có tham số qua SLF4J.
- Tách các bước nghiệp vụ bằng dòng trống để đặt breakpoint. Viết chú thích tiếng Việt cho quyết định quan trọng. Tránh stream, lambda, Optional lồng nhau và chia nhỏ quá mức. Giới hạn thay đổi trong phạm vi được giao.
- Khi đổi API, cập nhật Swagger, tài liệu và Postman. Viết JUnit, Mockito và Spring Security Test cho cả đường thành công lẫn từ chối truy cập. Kiểm tra đăng nhập sai, token hết hạn, khóa tài khoản và truy cập chéo khi thay đổi xác thực.
- Chạy `mvn clean test` và `mvn clean package`. Nếu cần kiểm tra SQL, dùng PostgreSQL riêng với schema gốc. Ghi rõ bài nào dùng mock, bài nào dùng database và phần nào chưa kiểm tra.
