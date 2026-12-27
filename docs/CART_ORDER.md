# UC15–UC23 • Giỏ hàng và đơn hàng

## Thay đổi

Đã hoàn thiện các API giỏ hàng và đơn hàng theo schema PostgreSQL hiện có. Interface và lớp Impl giữ nguyên cấu trúc FoodApp.

Giỏ hàng dùng giá món hiện tại cho mọi thay đổi số lượng, tính subtotal và tổng bằng BigDecimal, dùng khóa ghi trên User khi tạo giỏ lần đầu và khóa Cart cho các thao tác tiếp theo. Checkout lấy khóa User trước khóa Cart như thao tác thêm món, sao chép giá vào OrderItem, lưu Order trước, gắn đơn cho từng dòng rồi gọi orderItemRepository.saveAll() và cartService.clearCart() trong một giao dịch. Request không được điều khiển giá, tổng tiền, user hay paymentStatus.

Lịch sử chỉ trả đơn của người đăng nhập. Chủ đơn và ADMIN xem chi tiết. ADMIN có API phân trang từ database, lọc theo trạng thái, thống kê DISTINCT user và cập nhật trạng thái trong khóa ghi. Trạng thái được phép đi từ INITIALIZED sang CONFIRMED hoặc CANCELLED, từ CONFIRMED sang ON_THE_WAY hoặc CANCELLED, từ ON_THE_WAY sang DELIVERED. Trạng thái cuối không cho đổi. Trạng thái trùng hiện tại được chấp nhận mà không ghi lại.

## API

## API Menu và Category cho FE

| Method | Đường dẫn | Truy cập |
|---|---|---|
| GET | `/api/categories` | Công khai |
| GET | `/api/categories/{id}` | Công khai |
| POST | `/api/categories` | ADMIN |
| PUT | `/api/categories` | ADMIN, ID nằm trong body |
| DELETE | `/api/categories/{id}` | ADMIN |
| GET | `/api/menu?categoryId={id}&search={keyword}` | Công khai, hai bộ lọc tùy chọn |
| GET | `/api/menu/{id}` | Công khai |
| POST | `/api/menu` | ADMIN, multipart/form-data |
| PUT | `/api/menu/{id}` | ADMIN, multipart/form-data |
| DELETE | `/api/menu/{id}` | ADMIN |

Category nhận `name` và `description`. API tạo/cập nhật Menu tiếp tục nhận `name`, `description`, `price`, `categoryId` và `imageUrl` như JSON. Quản trị viên có thể tải ảnh lên `POST /api/menu/image` bằng multipart field `imageFile`; backend trả URL Cloudinary để lưu vào `imageUrl`. Phản hồi Menu chứa `categoryId` đúng cấu trúc type FE.

| Method | Đường dẫn | Truy cập |
|---|---|---|
| GET | `/api/cart` | Đã xác thực |
| POST | `/api/cart/items` | Đã xác thực |
| PUT | `/api/cart/items/increment/{menuId}` | Đã xác thực |
| PUT | `/api/cart/items/decrement/{menuId}` | Đã xác thực |
| DELETE | `/api/cart/items/{cartItemId}` | Đã xác thực, chỉ giỏ hiện tại |
| DELETE | `/api/cart` | Đã xác thực |
| POST | `/api/orders/checkout` | USER |
| GET | `/api/orders/my-orders` | Đơn của mình |
| GET | `/api/orders/{id}` | Chủ đơn hoặc ADMIN |
| GET | `/api/orders/order-item/{id}` | Chủ đơn hoặc ADMIN |
| GET | `/api/orders/all?page=0&size=10&orderStatus=CONFIRMED` | ADMIN |
| PUT | `/api/orders/update` | ADMIN, `{ "id": 1, "orderStatus": "CONFIRMED" }` |
| GET | `/api/orders/unique-customers` | ADMIN |

Thêm món nhận `menuId` và `quantity` tùy chọn. Số lượng bỏ trống hoặc bằng 0 thành 1. Mã món, số lượng và ID đơn phải là số nguyên hợp lệ. API trạng thái chỉ nhận tên enum ở dạng chuỗi.

## Kiểm thử

- JUnit CartServiceTest, OrderServiceTest và AccountRoleApiTest.
- SecurityApiTest bao gồm xác thực, phân quyền, sở hữu, kiểm tra đầu vào và mock payment.
- PostgreSQL tạm 17.10 khởi tạo bằng `C:/Users/dung/Downloads/khaddo_fooddb.sql`.
- Postman/Newman: 63 HTTP request, 90 assertion.
- HTTP tích hợp: hai request thêm món cùng lúc, hai lần checkout cùng lúc, hai Admin cập nhật đồng thời và 3 lượt checkout/xóa đồng thời.
- Rollback thật trong PostgreSQL khi quyền ghi OrderItem hoặc xóa CartItem bị thu hồi tạm thời cho user ứng dụng. Sau mỗi lỗi, Order, OrderItem và Cart được xác nhận vẫn nguyên trạng.
- Đã kiểm tra giá lúc checkout, giá OrderItem theo lịch sử, khách hàng duy nhất, phân trang, tạo giỏ đồng thời và tràn số lượng.

## Giới hạn dữ liệu

Tài khoản phải có địa chỉ giao hàng. Orders không có cột lưu bản sao địa chỉ, nên địa chỉ được kiểm tra từ User và không được lưu theo từng đơn. Trạng thái thanh toán giữ PENDING. Chưa tạo giao dịch VNPay, email, hoàn tiền, tồn kho hay mã giảm giá trong UC15–UC23.

Không có thay đổi nào đối với file SQL hoặc schema database.

## Chạy Postman

Import `postman/FoodApp-UC15-UC23.postman_collection.json`. Chọn API `/api/menu` để tra menu ID. Nhập `baseUrl`, `menuId`, `adminEmail` và `adminPassword` vào collection variables, rồi chạy collection từ đầu. Collection tự đăng ký và đăng nhập hai USER mới, tạo giỏ, checkout, kiểm tra quyền truy cập và phân trang. Chạy trên database thử nghiệm có quyền đăng ký USER.
