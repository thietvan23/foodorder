# FoodApp

Backend Spring Boot chạy trên Java 21 và PostgreSQL. Bản tích hợp giữ lịch sử Van tại `2a13e8e` và lấy mã nguồn, test, tài liệu, Postman cùng pom.xml từ `origin/main` tại `da84449`.

## Chạy trên máy phát triển

1. Nếu đã có fooddb, giữ nguyên dữ liệu. Với database trống, chạy [fooddb.sql](fooddb.sql) một lần để tạo bảng, vai trò USER và ADMIN cùng ba món mẫu.
2. Khi chuyển từ bộ cấp ID cũ sang IDENTITY, dừng các tiến trình ghi rồi chạy [sync-fooddb-ids.sql](sync-fooddb-ids.sql) trên database đã có đủ bảng và bộ đếm IDENTITY. Script chỉ tăng bộ đếm bị lệch, chạy lại được. Ứng dụng dùng `ddl-auto=validate`.
3. Trong PowerShell 7, chạy các lệnh dưới đây. Cấu hình mặc định dùng PostgreSQL tại localhost cổng 5432, tài khoản postgres, database fooddb. Có thể đặt DB_URL và DB_USERNAME để thay đổi.

```powershell
$env:DB_PASSWORD = Read-Host "Mật khẩu PostgreSQL" -MaskInput
$env:JWT_SECRET = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$env:SERVER_ADDRESS = "127.0.0.1"
$env:SPRING_PROFILES_ACTIVE = "mock-payment"
mvn test
mvn spring-boot:run
```

Giữ cùng JWT_SECRET để tiếp tục dùng token sau khi khởi động lại. Chỉ bật mock-payment khi thử nghiệm. Xem [Swagger](http://localhost:8090/swagger-ui/index.html) và [hướng dẫn xác thực](docs/SECURITY.md). Tải ảnh cần đặt `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY` và `CLOUDINARY_API_SECRET` trong môi trường chạy backend.

Đăng nhập Google dùng các biến `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `FRONTEND_BASE_URL`, `OAUTH2_COOKIE_SECURE` và `CORS_ALLOWED_ORIGINS`. Xem [hướng dẫn cấu hình Google OAuth](docs/GOOGLE_OAUTH.md). Không đặt Client Secret ở frontend.

## Đánh giá và email

Người mua gửi đánh giá món đã giao qua `POST /api/reviews`. Ứng dụng gửi email khi đặt hàng, thanh toán và vô hiệu hóa tài khoản nếu đã cấu hình SMTP. Xem [hướng dẫn](docs/REVIEW_EMAIL.md).

## Các thay đổi so với Van

Các đường dẫn Java dưới đây tính từ `src/main/java/com/haui/FoodApp`.

| Phần | File hoặc thư mục | Thay đổi |
|---|---|---|
| Xác thực | auth_users/, security/, role/, config/, exception/ | Đăng ký, đăng nhập JWT, phân quyền, hồ sơ và xử lý lỗi từ main |
| Danh mục và món | category/, menu/ | Thêm controller, service và repository từ main |
| Giỏ hàng | carts/controller/CartController.java, carts/Service/, carts/dto/ | Lấy tài khoản từ JWT, thêm món bằng menuId và quantity, tăng giảm số lượng, tính giá trên server |
| Đơn hàng | order/controller/, order/service/, order/repository/ | Checkout và lịch sử theo JWT, kiểm tra chủ đơn, phân quyền cập nhật trạng thái |
| Dữ liệu | Các thư mục entity/, enums/, src/main/resources/application.properties | Dùng IDENTITY, khóa ngoại và cấu hình môi trường từ main |
| Thanh toán | payment/controller/MockPaymentController.java, payment/service/, payment/repository/PaymentRepository.java, config/SecurityConfig.java | Khôi phục hai API đọc của Van. Service lấy ID qua CurrentUserService. Gửi lại cùng kết quả trả giao dịch cũ. Kết quả khác trả HTTP 409. Chặn thanh toán mới cho đơn đã hủy hoặc thất bại |
| Kiểm thử | src/test/java/com/haui/FoodApp/ | Giữ bộ test của main và thêm kiểm thử quyền xem giao dịch và gửi lại kết quả thanh toán trong SecurityApiTest |

## Đối chiếu với bản Van gốc

[Xem lịch sử từng commit và những thay đổi cần giữ để tích hợp JWT](docs/VAN.md).

Dùng `git diff 2a13e8e HEAD -- src/main/java/com/haui/FoodApp` để xem phần thay đổi so với bản trước khi có JWT.

- Cart giữ cách tạo giỏ khi chưa có và cộng dồn theo mã món. Khi xóa, chỉ tìm dòng trong giỏ của tài khoản đăng nhập. Thêm món vẫn nhận menuId và quantity, nay qua AddCartItemRequest.
- Order chuyển từng món trong giỏ thành OrderItem, tính lại thành tiền từ đơn giá đã lưu và số lượng rồi cộng thành tổng đơn. Theo luồng gốc của Van, service lưu đơn bằng save(), gắn đơn cho từng dòng, gọi saveAll() một lần rồi gọi cartService.clearCart() trong cùng giao dịch.
- Payment giữ các đường dẫn của Van và dùng tài khoản đăng nhập thay cho ID cố định. Khi gửi lại cùng kết quả cho cùng đơn, API trả về đúng transactionId đã tạo.

## Thử luồng mua hàng

Đăng ký rồi đăng nhập qua `/api/auth/register` và `/api/auth/login`. Dùng `data.token` trong Swagger Authorize. Mỗi request riêng gửi `Authorization: Bearer <token>`. Không truyền userId.

1. Lấy mã món từ `GET /api/menu`. Gọi `POST /api/cart/items` với `{"menuId":1,"quantity":2}` và thay 1 bằng mã món thực tế.
2. Gọi `POST /api/orders/checkout` không cần body. Lấy `data.id` của đơn.
3. Gọi `POST /api/payment/mock` với `{"orderId":3,"success":true}`, thay 3 bằng mã đơn. Chỉ chủ đơn được thanh toán.
4. Chủ giao dịch hoặc ADMIN được gọi `GET /api/payment/{paymentId}`. Mã giao dịch trong đường dẫn là ID số của bảng payments, khác mã đơn và chuỗi transactionId. Chỉ ADMIN được gọi `GET /api/payment/all`.

Xem thêm [API giỏ hàng và đơn hàng](docs/CART_ORDER.md) và [Postman](postman/).
