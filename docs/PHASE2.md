# FoodApp • UC04–UC07

Giai đoạn 2 bổ sung bảy endpoint. Xem [hướng dẫn chạy PostgreSQL, JWT và Swagger](SECURITY.md) và [Postman Collection](../postman/FoodApp-UC04-UC07.postman_collection.json). Mặc định ứng dụng dùng cổng 8090 và database `fooddb`. Tất cả request dưới đây dùng header `Authorization: Bearer <JWT>`.

## Endpoint và quyền truy cập

| UC | Phương thức và đường dẫn | Quyền | HTTP thành công |
|---|---|---|---|
| 04 | PUT `/api/users/update` | Tài khoản đang đăng nhập | 200 |
| 05 | DELETE `/api/users/deactivate` | Tài khoản đang đăng nhập, trừ ADMIN hoạt động cuối cùng | 200 |
| 06 | GET `/api/users/all` | ADMIN | 200 |
| 07 | GET `/api/roles` | ADMIN | 200 |
| 07 | POST `/api/roles` | ADMIN | 201 |
| 07 | PUT `/api/roles` | ADMIN | 200 |
| 07 | DELETE `/api/roles/{id}` | ADMIN | 200 |

### UC04 • Cập nhật hồ sơ

Gửi `multipart/form-data`. Ví dụ dùng curl với biến môi trường TOKEN.

```bash
curl -X PUT http://localhost:8090/api/users/update \
  -H "Authorization: Bearer $TOKEN" \
  -F "name=Nguyen Van A" \
  -F "address=Hai Phong" \
  -F "phoneNumber=0912345678" \
  -F "imageFile=@avatar.png"
```

Chỉ gửi những trường muốn thay đổi. Bỏ dòng `imageFile` để sửa văn bản khi chưa có S3. Tên, email, điện thoại và địa chỉ tối đa 255 ký tự. Không gửi chuỗi trống để xóa dữ liệu. Các trường ID, quyền, trạng thái, thời gian và URL ảnh do máy chủ quản lý. Dữ liệu gửi thêm cho các trường đó không được ghi.

```json
{
  "statusCode": 200,
  "message": "Cập nhật tài khoản thành công",
  "data": {
    "id": 42,
    "name": "Nguyen Van A",
    "email": "user@example.com",
    "phoneNumber": "0912345678",
    "address": "Hai Phong",
    "profileUrl": "https://example-bucket.s3.eu-west-1.amazonaws.com/profile/6cb556ee-393a-49f3-8aab-142d1c1df78c.png",
    "isActive": true,
    "roles": ["USER"]
  }
}
```

Khi đổi email hoặc mật khẩu, gửi `currentPassword` cùng `email` hoặc `password`. Mật khẩu mới từ 8 ký tự, tối đa 72 byte UTF-8. Email được bỏ khoảng trắng đầu cuối và chuyển về chữ thường. Sau khi đổi email, đăng nhập lại bằng email mới để lấy JWT. Kiểm tra JWT sử dụng cả email và ID. Đổi riêng mật khẩu không thu hồi JWT đã cấp.

### UC05 • Vô hiệu hóa

Gửi DELETE `/api/users/deactivate` không kèm body hoặc userId. Thao tác này vô hiệu hóa chính tài khoản đang đăng nhập. Dữ liệu liên quan vẫn được giữ nguyên. Các lần đăng nhập và sử dụng token cũ sau đó trả 401. Chưa có API kích hoạt lại.

```json
{"statusCode":200,"message":"Vô hiệu hóa tài khoản thành công"}
```

Để tránh hai ADMIN cùng rời hệ thống, service khóa bản ghi vai trò ADMIN rồi mới đếm tài khoản ADMIN đang hoạt động trong cùng transaction PostgreSQL. Nếu chỉ còn một ADMIN, request trả 409.

### UC06 • Tất cả tài khoản

Gửi GET `/api/users/all` không kèm body. Kết quả gồm cả tài khoản bị vô hiệu hóa, sắp xếp theo tên giảm dần, không phân trang. Ví dụ rút gọn cho database có hai tài khoản.

```json
{
  "statusCode": 200,
  "message": "Lấy danh sách người dùng thành công",
  "data": [
    {"id": 42, "name": "Linh", "email": "linh@example.org", "isActive": false, "roles": ["USER"]},
    {"id": 20, "name": "An", "email": "an@example.org", "isActive": true, "roles": ["USER", "ADMIN"]}
  ]
}
```

### UC07 • Vai trò

POST và PUT sử dụng `Content-Type: application/json`. ID bên dưới là ví dụ. Lấy ID thực tế từ GET hoặc response của POST.

| Request | Body gửi lên | Response mẫu |
|---|---|---|
| GET `/api/roles` | Không có | `{"statusCode":200,"message":"Lấy danh sách vai trò thành công","data":[{"id":1,"role":"USER"},{"id":2,"role":"ADMIN"}]}` |
| POST `/api/roles` | `{"role":" staff "}` | `{"statusCode":201,"message":"Thêm vai trò thành công","data":{"id":3,"role":"STAFF"}}` |
| PUT `/api/roles` | `{"id":3,"role":"MANAGER"}` | `{"statusCode":200,"message":"Cập nhật vai trò thành công","data":{"id":3,"role":"MANAGER"}}` |
| DELETE `/api/roles/3` | Không có | `{"statusCode":200,"message":"Xóa vai trò thành công"}` |

POST bỏ qua ID do client gửi. PUT cần ID dương. Hệ thống giữ nguyên USER và ADMIN, từ chối xóa vai trò còn được gán, kể cả khi tài khoản đã bị vô hiệu hóa. Thêm vai trò không tự gán cho người dùng và không tự cấp quyền quản trị. Khi một vai trò đã gán được đổi tên, JWT hiện tại lấy tên quyền mới ở request kế tiếp.

### Mã lỗi

| HTTP | Tình huống |
|---|---|
| 400 | Dữ liệu không hợp lệ, request không có trường cập nhật, thiếu currentPassword khi cần, thiếu ID khi sửa vai trò |
| 401 | Thiếu JWT, token sai, hết hạn hoặc tài khoản đã bị vô hiệu hóa |
| 403 | Không có quyền hoặc mật khẩu hiện tại sai |
| 404 | Vai trò không tồn tại |
| 409 | Trùng email hoặc vai trò, vai trò đang sử dụng, thay đổi quyền mặc định hoặc vô hiệu hóa ADMIN cuối |
| 413 | Ảnh vượt 5 MiB, kích thước giải mã vượt 16 triệu điểm ảnh hoặc request vượt giới hạn multipart |
| 415 | Sai kiểu nội dung hoặc không giải mã được JPEG, PNG, WebP |
| 500 | Lỗi hệ thống ngoài dự kiến |
| 503 | Chưa cấu hình S3, không lưu được ảnh hoặc URL dài hơn 255 ký tự |

Ví dụ xóa vai trò đã gán trả `{"statusCode":409,"message":"Vai trò đang được sử dụng"}`.

## Cấu hình ảnh đại diện

- Đặt `AWS_S3_BUCKET` và `AWS_REGION` cho tiến trình Spring Boot. Không có hai giá trị này, cập nhật văn bản vẫn hoạt động và ảnh hợp lệ trả 503.
- Cấp danh tính AWS bằng [chuỗi thông tin xác thực mặc định của AWS SDK Java](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/credentials-chain.html). Có thể dùng IAM role hoặc profile phát triển. Không ghi thông tin xác thực vào repository.
- Quyền cần cho luồng lưu và dọn ảnh là `s3:PutObject` và `s3:DeleteObject` trên `arn:aws:s3:::<bucket>/profile/*`. Ứng dụng không tự thay đổi ACL hay chính sách bucket. URL trả về là URL đối tượng thông thường. Với bucket riêng tư, khả năng đọc ảnh phụ thuộc chính sách truy cập.
- Tệp tối đa 5 MiB (5.242.880 byte), request multipart tối đa 6 MiB. Backend nhận diện và giải mã ảnh bằng ImageIO, dùng TwelveMonkeys cho WebP. Có giới hạn bổ sung 16 triệu điểm ảnh để tránh cấp phát quá nhiều bộ nhớ khi giải nén.
- Tên khóa có dạng `profile/<UUID>.jpeg`, `.png` hoặc `.webp`. Khi transaction commit mới xóa ảnh cũ thuộc bucket và đúng mẫu khóa. Khi rollback thì xóa ảnh mới. Nếu S3 từ chối thao tác dọn dẹp, hệ thống ghi cảnh báo kèm khóa đối tượng để xử lý lại. Chưa có tác vụ tự động thử lại khi tiến trình dừng đột ngột hoặc S3 mất kết nối.

## Chạy Postman

**Chỉ dùng database thử nghiệm riêng.** Collection có request đổi thông tin đăng nhập, xóa vai trò và vô hiệu hóa tài khoản. Không chạy toàn bộ theo thứ tự mặc định vì nhóm 06 cần USER còn hoạt động và môi trường không có dịch vụ ảnh.

1. Import [FoodApp-UC04-UC07.postman_collection.json](../postman/FoodApp-UC04-UC07.postman_collection.json). Đặt `baseUrl`, `email`, `password`, `newEmail`, `newPassword`, `adminEmail`, `adminPassword`. Dùng email chữ thường chưa tồn tại cho hai biến email USER và một ADMIN thử nghiệm đã có sẵn. Để trống biến môi trường trùng tên token bằng cách bỏ chúng khỏi môi trường. Collection tự lưu token sau đăng nhập.
2. Chạy **01** để tạo USER, kiểm tra UC01–UC03, đổi hồ sơ, email và mật khẩu. Sau bước này thông tin đăng nhập là `newEmail` và `newPassword`.
3. Chạy **02** với kho ảnh thử nghiệm. Chọn tệp tại Body → form-data nếu Postman không tự tìm thấy. `avatar.png` là PNG hợp lệ, `invalid.png` là tệp văn bản đổi đuôi và `oversize.png` là tệp 5.242.881 byte. Các tệp này do môi trường kiểm thử cung cấp.
4. Trước nhóm **03**, đặt `assignedRoleId` là ID vai trò tùy chỉnh đã gán cho ít nhất một người dùng thử. Không chọn USER hoặc ADMIN cho TC21. Chọn `roleName` và `renamedRole` chưa tồn tại. Nhóm này đăng nhập ADMIN và kiểm tra các thao tác vai trò.
5. Chỉ chạy nhóm **05** khi đã xác nhận database thử nghiệm có đúng một ADMIN hoạt động. Nếu có nhiều ADMIN, request sẽ vô hiệu hóa ADMIN đang đăng nhập.
6. Chạy **06** khi S3 không khả dụng, trước khi vô hiệu hóa USER. Có thể khởi động lại ứng dụng với cùng database và JWT_SECRET, bỏ cấu hình bucket. Dùng lại ảnh hợp lệ để kiểm tra 503 và URL cũ.
7. Chạy **04** cuối cùng. Nhóm này vô hiệu hóa USER vừa tạo và kiểm tra đăng nhập lại, JWT cũ, danh sách người dùng. Xóa các giá trị bí mật sau khi kiểm thử.

## Kết quả thực tế

Build bằng Java 21, Maven trên bản sao đã đối chiếu mã nguồn để tránh xóa tệp có sẵn trong target. PostgreSQL 17.10 tạm được khởi tạo bằng SQL gốc, dùng `ddl-auto=validate`. Không đổi bảng, cột, ràng buộc, quan hệ cascade hay dữ liệu trong database hiện tại.

| Kiểm tra | Kết quả |
|---|---|
| `mvn clean test` | BUILD SUCCESS, 63 test, 0 thất bại, 0 lỗi, 0 bỏ qua |
| `mvn clean package -DforkCount=0` | BUILD SUCCESS, chạy lại 63 test, tạo JAR |
| JUnit | 33 test hồi quy và 30 test tài khoản, vai trò gồm TC01–TC26 cùng 4 test bổ sung |
| Newman với JAR và PostgreSQL tạm | 37 request, 86 kiểm tra đạt, không có lỗi |
| Xung đột dữ liệu đồng thời | Đổi trùng email nhận 200 và 409. Tạo trùng vai trò nhận 201 và 409. Hai ADMIN cùng tự vô hiệu hóa nhận 200 và 409, còn đúng một ADMIN hoạt động |
| Ảnh | Đã thử lưu và thay PNG, JPEG, WebP bằng AWS SDK với S3rver cục bộ. Đã kiểm tra xóa ảnh sau commit và dọn ảnh mới khi PostgreSQL rollback do trùng email |
| Bảo toàn dữ liệu | Đã kiểm tra đơn, chi tiết đơn, thanh toán, đánh giá, vai trò, giỏ và dòng giỏ vẫn còn sau vô hiệu hóa |

Chưa kiểm tra với bucket AWS thật. UC05 gửi email xác nhận khi đã [cấu hình SMTP](REVIEW_EMAIL.md). Chưa có API gán vai trò cho người dùng. Không thay đổi nghiệp vụ giỏ hàng, đơn hàng hoặc thanh toán.

## Danh sách tệp

Các đường dẫn Java chính tính từ `src/main/java/com/haui/FoodApp/`.

| Tệp tạo mới | Chức năng |
|---|---|
| `auth_users/dto/UpdateUserRequest.java` | Dữ liệu được phép cập nhật |
| `auth_users/service/AwsS3Service.java`, `auth_users/service/AwsS3ServiceImpl.java`, `config/AwsS3Config.java` | Kiểm tra ảnh và lưu trữ |
| `role/dto/RoleDTO.java`, `role/controller/RoleController.java`, `role/service/RoleService.java`, `role/service/RoleServiceImpl.java` | Quản lý vai trò |
| `src/test/java/com/haui/FoodApp/security/AccountRoleApiTest.java` | Kiểm thử giai đoạn 2 |
| `postman/FoodApp-UC04-UC07.postman_collection.json`, `docs/PHASE2.md` | Collection và hướng dẫn |

| Tệp chỉnh sửa | Chức năng |
|---|---|
| `auth_users/controller/UserController.java`, `auth_users/service/UserService.java`, `auth_users/service/UserServiceImpl.java` | UC04, UC05, UC06 |
| `auth_users/repository/UserRepository.java`, `role/repository/RoleRepository.java` | Truy vấn và khóa bản ghi |
| `config/SecurityConfig.java`, `exception/GlobalExceptionHandler.java` | Quyền truy cập và lỗi |
| `pom.xml`, `src/main/resources/application.properties` | AWS SDK, WebP, giới hạn multipart và cấu hình môi trường |
| `src/test/java/com/haui/FoodApp/security/SecurityApiTest.java`, `docs/SECURITY.md` | Cập nhật dependency kiểm thử và tài liệu giai đoạn 1 |
