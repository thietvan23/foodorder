# Đánh giá món ăn và email thông báo (UC-27, UC-28, UC-29)

Dựa trên module `review` và `email_notification` của [Khaddo-Backend](https://github.com/abdulazizzisan/Khaddo-Backend/), chỉnh theo [quy ước của dự án](../CODING_CONVENTION.md).

## API đánh giá

| UC | API | Quyền |
|---|---|---|
| UC-27 | POST `/api/reviews` | Đã đăng nhập |
| UC-28 | GET `/api/reviews/menu-item/{menuId}` | Công khai |
| UC-28 | GET `/api/reviews/menu-item/rating/{menuId}` | Công khai |

```json
{"orderId": 3, "menuId": 1, "rating": 9, "comment": "Rất ngon"}
```

`rating` là số nguyên từ 1 đến 10. `comment` không bắt buộc, tối đa 500 ký tự. Người gửi lấy từ JWT.

| HTTP | Khi nào |
|---|---|
| 201 | Gửi đánh giá thành công |
| 400 | Dữ liệu sai, đơn chưa DELIVERED hoặc món không có trong đơn |
| 401 | Chưa đăng nhập |
| 404 | Không có món, hoặc đơn không thuộc tài khoản đăng nhập |
| 409 | Đã đánh giá món này trong đơn đó |

Danh sách xếp mới nhất trước và chỉ hiện tên người gửi. Món chưa có đánh giá có điểm trung bình 0.0.

## Trên web

- Mở một món trong thực đơn để xem điểm trung bình và các đánh giá. Ban đầu hiện 5 đánh giá mới nhất.
- Vào **Tài khoản**, **Đơn của tôi**, chọn đơn đã giao rồi bấm **Đánh giá** cạnh món. Món đã đánh giá trong đơn đó sẽ hiện lại đánh giá cũ.

## Email

`EmailNotificationService.sendNotification()` chạy ở luồng riêng nhờ `@Async`, gửi email HTML rồi lưu vào bảng `notifications`. Email gửi lỗi không làm hỏng đơn hàng, không được gửi lại và không được lưu log.

| Sự kiện | Mẫu trong `src/main/resources/templates` |
|---|---|
| Đặt hàng | `order-confirmation.html` |
| Thanh toán thành công, thất bại | `payment-success.html`, `payment-failed.html` |
| Vô hiệu hóa tài khoản | `account-deactivation-confirmation.html` |

Đặt biến môi trường trước khi chạy. Với Gmail, dùng [mật khẩu ứng dụng](https://support.google.com/accounts/answer/185833), không dùng mật khẩu đăng nhập.

```powershell
$env:MAIL_USERNAME = "dia-chi-gui@gmail.com"
$env:MAIL_PASSWORD = Read-Host "Mật khẩu ứng dụng" -MaskInput
```

Nếu để trống `MAIL_USERNAME`, ứng dụng bỏ qua việc gửi email. Có thể đổi `MAIL_HOST`, `MAIL_PORT`, `MAIL_FROM` và `BASE_PAYMENT_LINK` (liên kết của nút thanh toán trong email).

## Thử API

Import `postman/FoodApp-UC27-UC28.postman_collection.json`, đặt `token`, `orderId` (đơn DELIVERED) và `menuId`.
