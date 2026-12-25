# Đối chiếu code của Van

Mốc gốc là `2a13e8e`, commit cuối của Van trước hai thay đổi của Lê Vũ Dũng. Lệnh `git diff 2a13e8e 3a766f4 -- src` cho kết quả trống. PR #7 đưa đúng mã nguồn đó vào main.

## Lịch sử theo commit

| Commit | Nội dung liên quan |
|---|---|
| 137af91 | Khởi tạo repository |
| 157b738 | Khởi tạo trên nhánh main, ngoài chuỗi commit trực tiếp của Van |
| e85d07e | Tạo cấu trúc thư mục com.kolu |
| f42a8c5 | Thêm ứng dụng, entity User, Cart, CartItem, Order, OrderItem, Menu và các entity liên quan |
| d42e436 | Thêm entity Payment |
| 064d5c6 | Thêm controller, service, DTO và repository cho giỏ hàng, thêm Notification |
| a068ced | Thêm Order và thanh toán giả lập. Các thao tác ghi giỏ chuyển sang findByUserIdForUpdate |
| 31a67f8 | Chuyển package từ com.kolu sang com.haui, bỏ TemplateEngine không dùng |
| 4eacef4 | Thêm OrderStatus |
| 231c3dc | Thêm NotificationType |
| 8b056de | Bổ sung xem danh sách và chi tiết giao dịch |
| 2a13e8e | Chuyển tạo PaymentResult vào service và thống nhất Response |
| cafeae2 | Thêm Auth, User, Role, Menu, Category và kiểm thử. Viết lại nhiều hàm Cart, Order và bỏ hai API đọc Payment |
| da84449 | Sửa controller và service thanh toán, đổi cách xử lý thanh toán lặp |
| 5a64ec4 | Ghép hai nhánh, khôi phục API đọc thanh toán. Cart và Order vẫn theo bản cập nhật |
| 5e5b7e5 | PR #8 đưa bản tích hợp vào main |
| 4859818 | Đưa lại một phần logic Van và cách trả giao dịch cũ. Checkout vẫn lưu bằng cascade, chưa gọi lại saveAll và clearCart của Van |

## Các phần còn khác bản gốc và lý do

| Thành phần | Phần giữ lại hoặc điều chỉnh |
|---|---|
| CartController, CartService, CartServiceImpl | Giữ sáu hàm nghiệp vụ của Van. JWT thay cho userId và 1L. Giữ endpoint giảm số lượng, kiểm tra đầu vào và khóa khi tạo giỏ từ bản cập nhật. |
| CartServiceImpl | Tìm theo menu.id thay vì so sánh đối tượng Menu với Long. Chỉ xóa dòng thuộc giỏ đang đăng nhập. Cập nhật cả đơn giá và thành tiền, chặn tràn số. Không sửa reviews của entity khi đọc giỏ. |
| CartDTO | Giữ trường menuId gốc. Tổng số lượng dùng long, từng dòng dùng int. Request thêm món dùng AddCartItemRequest để kiểm tra đầu vào. |
| OrderController, OrderService, OrderServiceImpl | Khôi phục quy trình save đơn, gắn đơn vào từng dòng, saveAll chi tiết rồi gọi cartService.clearCart(). Tính tổng từ đơn giá trong giỏ và số lượng. Trả OrderDTO có ID để thanh toán. |
| Đọc và cập nhật đơn | Truy vấn theo chủ đơn hoặc ADMIN. Phân trang dùng tham số thật. Giữ UpdateOrderStatusRequest, khóa ghi, quyền ADMIN và kiểm tra chuyển trạng thái. |
| MockPaymentController, PaymentService, MockPaymentService | Giữ ba API của Van và cách tạo PaymentResult. Khi gửi lại cùng kết quả, trả giao dịch cũ. Giữ kiểm tra chủ đơn, quyền đọc, trạng thái hủy và giao dịch xung đột. |
| Entity và repository | Giữ ánh xạ PostgreSQL của bản cập nhật, gồm IDENTITY, numeric, ràng buộc, thời điểm tạo đơn và quan hệ Review. Tiếp tục dùng truy vấn khóa và kiểm tra chủ sở hữu. |
| Auth, User, Role, Security, Menu, Category | Giữ từ bản tích hợp. SecurityConfig cho phép người đã đăng nhập truy cập đường dẫn chi tiết thanh toán, service kiểm tra quyền sở hữu. |
| OrderServiceTest | Kiểm tra luồng lưu tách đơn và chi tiết, cả khi ghi đơn thất bại và khi ghi chi tiết thất bại. |

## Tự đối chiếu theo file

Chạy tại thư mục chứa pom.xml trên nhánh Van.

```powershell
git diff 2a13e8e HEAD -- src/main/java/com/haui/FoodApp/carts
git diff 2a13e8e HEAD -- src/main/java/com/haui/FoodApp/order
git diff 2a13e8e HEAD -- src/main/java/com/haui/FoodApp/payment
git diff 4859818 HEAD -- src
```
