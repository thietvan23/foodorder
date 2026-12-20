# FoodApp • Xác thực và phân quyền

Xem [UC04–UC07 và kết quả kiểm thử mới nhất](PHASE2.md) cho chức năng cập nhật hồ sơ, vô hiệu hóa và quản lý người dùng, vai trò.

Ứng dụng chạy ở cổng `8090`. Ba API của giai đoạn 1 gồm đăng ký, đăng nhập và xem tài khoản hiện tại. Giỏ hàng và đơn hàng dùng ID lấy từ tài khoản đã xác thực. Client không cần gửi `userId`.

**Thay đổi đối với client** • Đăng ký yêu cầu đủ họ tên, email, mật khẩu, điện thoại và địa chỉ. Đăng nhập trả hồ sơ trong `data.user`, quyền trong `data.user.roles`, token trong `data.token` và thời hạn theo giây trong `data.expiresIn`. Đăng ký và xem tài khoản trả trực tiếp `UserDTO` trong `data`.

## Chạy với PostgreSQL

1. Dùng Java 21, Maven và PostgreSQL. Nếu đã có `fooddb` đúng cấu trúc, giữ nguyên database này. Khi tạo môi trường mới, tạo database trống `fooddb` rồi chạy `khaddo_fooddb.sql` một lần trong pgAdmin. File cung cấp cả hai vai trò `USER`, `ADMIN` và dữ liệu món mẫu.
2. Đặt biến môi trường cho tiến trình Spring Boot. Ví dụ sau dùng PowerShell 7 trong thư mục chứa `pom.xml`.

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/fooddb"
$env:DB_USERNAME = "postgres"
$env:DB_PASSWORD = Read-Host "Mật khẩu PostgreSQL" -MaskInput
$env:JWT_SECRET = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$env:JWT_EXPIRATION_MS = "86400000"
$env:CORS_ALLOWED_ORIGINS = "http://localhost:5173,http://localhost:3000"
mvn spring-boot:run
```

3. Mở [Swagger UI](http://localhost:8090/swagger-ui/index.html) hoặc [OpenAPI JSON](http://localhost:8090/v3/api-docs). Gọi login, chọn **Authorize** và dán riêng giá trị `data.token`. Khi gọi HTTP trực tiếp, dùng `Authorization: Bearer <token>`.

`DB_PASSWORD` và `JWT_SECRET` là bắt buộc. Secret dùng Base64 chuẩn của ít nhất 32 byte ngẫu nhiên. Lệnh trên sinh khóa mới cho môi trường phát triển. Ở môi trường dùng chung, lưu khóa trong kho bí mật và cấp cùng một giá trị cho các instance. Đổi khóa làm mất hiệu lực token cũ. Thời hạn mặc định là 24 giờ, tối thiểu 1000 ms. CORS mặc định không cho phép origin khác. Chỉ liệt kê origin thực tế cần dùng, phân tách bằng dấu phẩy.

Nếu PostgreSQL trên Windows báo không nhận múi giờ `Asia/Saigon`, chạy `mvn spring-boot:run "-Dspring-boot.run.jvmArguments=-Duser.timezone=Asia/Ho_Chi_Minh"`. Khi dùng IntelliJ, đặt `-Duser.timezone=Asia/Ho_Chi_Minh` trong VM options và khai báo các biến môi trường ở Run Configuration.

Hibernate dùng `ddl-auto=validate`, `open-in-view=false`. Ứng dụng không tạo hay sửa bảng. Nếu thiếu vai trò USER, đăng ký trả 404 và không tạo tài khoản. Để kiểm thử quản trị, dùng tài khoản đã được người quản trị cấp ADMIN trong `users_roles`. Tài khoản chỉ có ADMIN cần thêm USER để đặt hàng.

## API và quyền truy cập

Các dòng ghi “của mình” luôn giới hạn theo chủ sở hữu, kể cả khi tài khoản có ADMIN. Đọc hay thao tác trên ID tài nguyên của người khác trả 404. Tham số `userId` bổ sung không thay đổi tài khoản thao tác.

| Phương thức và đường dẫn | Quyền | Chức năng |
|---|---|---|
| POST `/api/auth/register` | Công khai | Tạo tài khoản chỉ có USER |
| POST `/api/auth/login` | Công khai | Xác thực bằng email và mật khẩu |
| GET `/api/users/account` | Đã xác thực | Thông tin tài khoản hiện tại |
| PUT `/api/users/update` | Đã xác thực | Cập nhật hồ sơ và ảnh đại diện của mình |
| DELETE `/api/users/deactivate` | Đã xác thực | Vô hiệu hóa tài khoản của mình |
| GET `/api/users/all` | ADMIN | Xem toàn bộ người dùng |
| GET, POST, PUT `/api/roles` | ADMIN | Xem, tạo và đổi tên vai trò |
| DELETE `/api/roles/{id}` | ADMIN | Xóa vai trò chưa dùng |
| GET `/api/cart` | Đã xác thực | Xem giỏ của mình |
| POST `/api/cart/items` | Đã xác thực | Thêm món vào giỏ của mình |
| PUT `/api/cart/items/increment/{menuId}` | Đã xác thực | Tăng số lượng |
| DELETE `/api/cart/items/{cartItemId}` | Đã xác thực | Xóa một dòng trong giỏ của mình |
| DELETE `/api/cart` | Đã xác thực | Làm trống giỏ của mình |
| POST `/api/orders/checkout` | USER | Đặt hàng từ giỏ, cần địa chỉ giao hàng |
| GET `/api/orders/my-orders` | Đã xác thực | Liệt kê đơn của mình |
| GET `/api/orders/{id}` | Đã xác thực | Xem đơn của mình |
| GET `/api/orders/order-item/{id}` | Đã xác thực | Xem một dòng trong đơn của mình |
| GET `/api/orders/all` | ADMIN | Toàn bộ đơn, hỗ trợ page, size và orderStatus |
| GET `/api/orders/unique-customers` | ADMIN | Đếm số khách đã đặt hàng |
| PUT `/api/orders/update` | ADMIN | Cập nhật trạng thái theo id và orderStatus |

**Các đường dẫn dự kiến** chỉ có quy tắc phân quyền. Giai đoạn này chưa thêm controller cho chúng.

| Nhóm | Quy tắc |
|---|---|
| `/api/menu/**`, `/api/categories/**` | GET công khai, thao tác ghi cần ADMIN |
| `/api/reviews/**` | GET công khai, POST cần xác thực, sửa và xóa cần ADMIN |
| Các đường dẫn `/api/users/**` còn lại, `/api/admin/**` | ADMIN |
| GET `/api/payment/all`, `/api/payments/all` | ADMIN |
| API chưa khai báo | Từ chối mặc định |

Swagger và tài liệu OpenAPI được đọc công khai. Với request công khai, bỏ hẳn Authorization nếu chưa đăng nhập. Header sai hoặc token hết hạn trả 401. Quyền và trạng thái được tải từ PostgreSQL mỗi lần xác thực JWT. Token chỉ chứa email, ID, thời điểm phát hành và hết hạn. Việc khóa tài khoản có hiệu lực ở request tiếp theo.

## Request và response mẫu

### UC01 • POST `/api/auth/register`

Gửi JSON với `Content-Type: application/json`. Cả năm trường đều bắt buộc. Mật khẩu từ 8 ký tự đến 72 byte UTF-8. Server bỏ khoảng trắng hai đầu email, chuyển email về chữ thường và luôn gán quyền USER. Các trường quyền hoặc trạng thái client gửi thêm không có tác dụng.

```json
{
  "name": "Nguyen Van A",
  "email": "user@example.com",
  "password": "DemoPass123!",
  "phoneNumber": "0912345678",
  "address": "Ha Noi"
}
```

HTTP 201

```json
{
  "statusCode": 201,
  "message": "Đăng ký tài khoản thành công",
  "data": {
    "id": 42,
    "email": "user@example.com",
    "name": "Nguyen Van A",
    "phoneNumber": "0912345678",
    "isActive": true,
    "address": "Ha Noi",
    "roles": [
      "USER"
    ]
  }
}
```

### UC02 • POST `/api/auth/login`

```json
{
  "email": "user@example.com",
  "password": "DemoPass123!"
}
```

HTTP 200

```json
{
  "statusCode": 200,
  "message": "Đăng nhập thành công",
  "data": {
    "token": "<JWT>",
    "tokenType": "Bearer",
    "expiresIn": 86400,
    "user": {
      "id": 42,
      "email": "user@example.com",
      "name": "Nguyen Van A",
      "phoneNumber": "0912345678",
      "isActive": true,
      "address": "Ha Noi",
      "roles": [
        "USER"
      ]
    }
  }
}
```

Ví dụ dùng thời hạn mặc định `JWT_EXPIRATION_MS=86400000`. Khi đặt `JWT_EXPIRATION_MS=3600000`, `expiresIn` trả về 3600. Mật khẩu không xuất hiện trong JWT hay response.

### UC03 • GET `/api/users/account`

```http
GET /api/users/account HTTP/1.1
Host: localhost:8090
Authorization: Bearer <JWT>
```

HTTP 200

```json
{
  "statusCode": 200,
  "message": "Thông tin tài khoản",
  "data": {
    "id": 42,
    "email": "user@example.com",
    "name": "Nguyen Van A",
    "phoneNumber": "0912345678",
    "isActive": true,
    "address": "Ha Noi",
    "roles": [
      "USER"
    ]
  }
}
```

Nếu người dùng có ảnh, `profileUrl` sẽ xuất hiện trong hồ sơ. Các trường null được bỏ qua.

### Các lỗi thường gặp

| HTTP | Ý nghĩa |
|---|---|
| 400 | Thiếu trường bắt buộc, email sai, mật khẩu không hợp lệ hoặc JSON sai |
| 401 | Thiếu token, token sai hoặc hết hạn, thông tin đăng nhập sai hoặc tài khoản bị khóa |
| 403 | Không đủ quyền |
| 404 | Thiếu tài nguyên, thiếu vai trò USER khi đăng ký hoặc tài nguyên thuộc tài khoản khác |
| 409 | Trùng email, kể cả hai đăng ký đồng thời |
| 500 | Lỗi hệ thống |

```json
{
  "statusCode": 401,
  "message": "Email hoặc mật khẩu không chính xác"
}
```

## Kiểm tra bằng Postman

Import [Khaddo.postman_collection.json](../postman/Khaddo.postman_collection.json) vào Postman. Dùng database thử nghiệm. Collection có các request ghi và xóa dữ liệu.

1. Đặt `baseUrl`, `email`, `password` và `menuId`. Dùng email mới để đăng ký. Giữ mật khẩu trong môi trường cục bộ. Không khai báo biến môi trường trùng tên với biến collection `token` hoặc `adminToken`.
2. Chạy thư mục **01 • UC01–UC03**. Request đăng nhập lưu JWT và ID tài khoản. Request xem hồ sơ kiểm tra lại ID bằng token. Hai request cuối kiểm tra thiếu token (401) và USER vào API quản trị (403).
3. Nhóm 02 cần một ID món có thật. Xem giỏ tự lưu `cartItemId`. Sau khi đặt hàng, xem danh sách đơn để lưu `orderId` và `orderItemId`.
4. Với tài khoản quản trị thử nghiệm, đặt `adminEmail` và `adminPassword`. Chạy nhóm 03 để lưu `adminToken` và kiểm tra danh sách đơn, số lượng khách hàng.
5. Nhóm 04 thay đổi trạng thái đơn và xóa dữ liệu giỏ. Chỉ chạy với dữ liệu dành cho thử nghiệm. Sau checkout, giỏ trống nên phải thêm món và lấy lại `cartItemId` trước khi thử xóa.
6. Xóa giá trị token cục bộ trước khi chia sẻ collection.

## Cấu trúc package và thay đổi ở giai đoạn 1

Đường dẫn bên dưới tính từ `src/main/java/com/haui/FoodApp/`. Quy ước cho các lần phát triển tiếp theo nằm tại [CODING_CONVENTION.md](../CODING_CONVENTION.md).

```text
auth_users/
  controller/    AuthController, UserController
  dto/           RegisterRequest, LoginRequest, LoginResponse, UserDTO
  entity/        User
  repository/    UserRepository
  service/       AuthService, AuthServiceImpl, UserService, UserServiceImpl
role/
  entity/        Role
  repository/    RoleRepository
config/          ModelMapperConfig, SecurityConfig
security/        AccountPrincipal, CurrentUserService, CustomUserDetailsService,
                 JwtService, JwtAuthenticationFilter
exception/       BadRequestException, ConflictException, NotFoundException,
                 GlobalExceptionHandler, JwtAuthenticationEntryPoint, CustomAccessDeniedHandler
response/        Response
```

| Thay đổi trong lần triển khai này | Tệp |
|---|---|
| Tạo mới | `auth_users/dto/LoginResponse.java`, `auth_users/service/AuthServiceImpl.java`, `auth_users/service/UserService.java`, `auth_users/service/UserServiceImpl.java` |
| Tạo mới | `exception/BadRequestException.java`, `exception/ConflictException.java`, `CODING_CONVENTION.md` ở thư mục gốc |
| Chuyển từ security | `config/SecurityConfig.java`, `exception/JwtAuthenticationEntryPoint.java`, `exception/CustomAccessDeniedHandler.java` |
| Bỏ DTO cũ | `auth_users/dto/AuthResponse.java` được thay bằng `UserDTO` và `LoginResponse` |
| Sửa controller và service | `auth_users/controller/AuthController.java`, `auth_users/controller/UserController.java`, `auth_users/service/AuthService.java` |
| Sửa DTO và truy vấn | `auth_users/dto/RegisterRequest.java`, `auth_users/dto/LoginRequest.java`, `auth_users/dto/UserDTO.java`, `auth_users/repository/UserRepository.java` |
| Sửa cấu hình và lỗi | `config/ModelMapperConfig.java`, `exception/GlobalExceptionHandler.java` |
| Sửa xác thực | `security/AccountPrincipal.java`, `security/CustomUserDetailsService.java`, `security/CurrentUserService.java`, `security/JwtAuthenticationFilter.java`, `security/JwtService.java` |
| Tích hợp người dùng hiện tại | `carts/Service/CartServiceImpl.java`, `order/service/OrderServiceImpl.java`, `payment/service/MockPaymentService.java` |
| Sửa ngoài thư mục Java chính | `src/test/java/com/haui/FoodApp/security/SecurityApiTest.java`, `postman/Khaddo.postman_collection.json`, `docs/SECURITY.md` |

Giữ nguyên `pom.xml`, cấu hình kết nối, `User`, `Role`, `RoleRepository`, `Response`, các quan hệ cascade và SQL. Dự án tiếp tục dùng JJWT 0.13.0. Thông tin người dùng lấy từ `AccountPrincipal` trong SecurityContext, sau đó service truy vấn dữ liệu theo ID đã xác thực.

## Kết quả kiểm thử giai đoạn 1

Chạy bằng JDK 21, Maven 3.9.12 trên bản sao của `src` và `pom.xml` để giữ nguyên các tệp có sẵn trong `target`. JAR được đóng gói lại từ mã nguồn đã kiểm thử.

| Kiểm tra | Kết quả |
|---|---|
| `mvn clean test` | BUILD SUCCESS, 33 test, 0 thất bại, 0 lỗi, 0 bỏ qua |
| `mvn clean package` | BUILD SUCCESS, chạy lại 33 test và tạo JAR |
| Newman nhóm 01 | 5 request, 15 kiểm tra đạt |
| Newman nhóm 02 | 7 request, 14 kiểm tra đạt |
| Newman nhóm 03 | 3 request, 7 kiểm tra đạt |
| Newman nhóm 04 | 3 request, 6 kiểm tra đạt |

JUnit dùng MockMvc, Spring Security Test và repository giả lập. Test phân quyền thực đơn dùng controller chỉ tồn tại trong test. Kiểm thử quyền của mock payment dùng repository giả và không kết nối PostgreSQL.

Kiểm tra riêng bằng JAR chạy trên loopback và PostgreSQL 17.10 tạm, database `fooddb` tạo từ file SQL gốc, không bật mock payment. Đã chạy đủ 18 request của collection, kiểm tra 42 điều kiện bằng Newman. Đã kiểm tra OpenAPI có Bearer và 201 khi đăng ký, trạng thái kích hoạt, BCrypt, thời gian tạo và cập nhật, số tiền đơn hàng, từ chối truy cập giỏ và đơn của tài khoản khác, thay đổi quyền ADMIN và khóa tài khoản khi JWT còn hạn. Hai request đồng thời đăng ký cùng email sau chuẩn hóa nhận 201 và 409, database chỉ có một bản ghi.

## Phần ngoài phạm vi và lưu ý

- Không thay đổi database của người dùng. Khi dùng dữ liệu có sẵn, email nên được lưu theo dạng chữ thường đã chuẩn hóa. Repository dùng `findByEmail` và `existsByEmail` theo yêu cầu, PostgreSQL so sánh chuỗi chính xác. Không chạy chuyển đổi dữ liệu cũ.
- SQL chỉ chấp nhận VNPAY. Giữ nguyên mã giả lập trong profile riêng và không bật trên schema này. Chưa triển khai VNPay, GET `/api/payment/{paymentId}` hoặc danh sách giao dịch. Đường dẫn chi tiết thanh toán hiện bị từ chối mặc định. Khi có nghiệp vụ đọc giao dịch, cần truy vấn theo cả ID giao dịch và ID chủ sở hữu.
- Chưa triển khai controller danh mục, thực đơn, đánh giá, email hay frontend. Quy tắc truy cập đã khai báo không tự tạo endpoint.
