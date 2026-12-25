# Gợi ý món ăn

## Chạy thử

Backend đọc `GOOGLE_API_KEY` khi khởi động. Nếu biến này chưa được đặt, backend dùng `GEMINI_API_KEY` để tương thích với cấu hình cũ. Nếu không có khóa, hệ thống chọn món theo doanh số.

Nếu dùng kho bí mật, hãy cấp biến `GOOGLE_API_KEY` cho tiến trình chạy Spring Boot. Trong IntelliJ, chọn **Run → Edit Configurations → FoodAppApplication → Environment variables**. Chạy lại ứng dụng sau khi thay đổi. Không đưa giá trị khóa vào Git, JavaScript hay yêu cầu từ trình duyệt.

Nếu chạy bằng PowerShell 7, có thể nhập ẩn trong cùng phiên trước khi khởi động theo [README](../README.md).

```powershell
if (-not $env:GOOGLE_API_KEY -and -not $env:GEMINI_API_KEY) {
    $env:GOOGLE_API_KEY = Read-Host "Google API key" -MaskInput
}
```

Backend dùng `GEMINI_MODEL` (mặc định `gemini-3.1-flash-lite`). Để thử miễn phí, dùng khóa thuộc dự án có hạn mức miễn phí. Kiểm tra [giá Gemini](https://ai.google.dev/gemini-api/docs/pricing) trong tài khoản. Backend không kiểm tra gói thanh toán của khóa.

Đăng nhập qua `POST /api/auth/login`. Dùng `data.token` trong Swagger Authorize hoặc biến môi trường Postman `token` của [collection gợi ý món ăn](../postman/FoodApp-Recommendations.postman_collection.json). Chỉ gửi JWT của FoodApp từ ứng dụng.

```http
POST /api/menu/recommendations
Authorization: Bearer <token>
Content-Type: application/json

{"prompt":"Muốn ăn gì nhẹ, ít cay"}
```

API trả HTTP 400 nếu thiếu câu yêu cầu, chỉ có khoảng trắng hoặc vượt 300 ký tự. Thiếu JWT hợp lệ trả 401. Khi thành công, HTTP 200 và `data` là danh sách tối đa 3 MenuDTO như `GET /api/menu`. Giữ thứ tự phần tử khi hiển thị.

| meta.source | Ý nghĩa |
| --- | --- |
| AI | Gemini đã xếp hạng các món. |
| BEST_SELLERS | Xếp theo tổng số phần trong đơn DELIVERED, sau đó theo ID tăng dần. Khi chưa có đơn đã giao, thứ tự chỉ dựa vào ID. |
| EMPTY | Không còn món sau khi lọc. Trường data là mảng rỗng. |

## Khi chỉ thấy món bán chạy

Thử câu “Cơm gà ít cay” sau khi đăng nhập. Kiểm tra `meta.source` và `meta.reason` trong phản hồi của `POST /api/menu/recommendations`. Chỉ `source=AI` xác nhận Gemini đã xếp hạng thành công. Không gửi khóa, JWT hoặc ảnh chụp phần tiêu đề yêu cầu để chẩn đoán.

| Mã dự phòng | Cách xử lý |
|---|---|
| `MISSING_KEY` | Kiểm tra biến môi trường của đúng tiến trình chạy ứng dụng, rồi khởi động lại. |
| `NO_TAGS` | Nhập tên món hoặc khẩu vị có dấu. |
| `BAD_REQUEST` | Kiểm tra cấu hình khóa, mô hình và định dạng yêu cầu. |
| `ACCESS_DENIED` | Kiểm tra quyền sử dụng dịch vụ của khóa. |
| `MODEL_NOT_FOUND` | Kiểm tra tên mô hình trong `GEMINI_MODEL`. |
| `RATE_LIMIT` | Kiểm tra hạn mức hoặc thử lại sau. |
| `CONNECTION_ERROR` | Kiểm tra kết nối và thời gian chờ. |
| `INVALID_RESPONSE` | Phản hồi không có danh sách ID hợp lệ. Thử lại với yêu cầu khác. |
| `PROVIDER_ERROR` | Kiểm tra trạng thái dịch vụ và mã HTTP trong nhật ký máy chủ. |

## Cách chọn món

1. Backend nhận diện một tập từ khóa tiếng Việt có dấu trong [MenuPreferences](../src/main/java/com/haui/FoodApp/menu/service/MenuPreferences.java). Ví dụ, “nhẹ” ưu tiên salad, gỏi, súp, cháo, cuốn và rau. Với “ít cay”, bộ lọc bỏ món có từ cay, ớt, sa tế hoặc spicy trong tên hay mô tả, có xét các cụm “ít cay” và “không cay”.
2. PostgreSQL lấy tối đa 25 món, ưu tiên từ khóa khớp rồi doanh số. Dữ liệu mẫu chỉ có 3 món. Các tiêu chí chỉ mang tính gợi ý vì thực đơn chưa có mức cay hay danh sách thành phần chuẩn hóa. Không dùng kết quả để xác nhận an toàn dị ứng hoặc chế độ ăn bắt buộc.
3. AI chỉ nhận số lượng cần chọn, nhãn khẩu vị định sẵn và ID, tên, mô tả, giá món công khai. Backend giữ lại câu nhập gốc, thông tin tài khoản, JWT, đơn hàng và doanh số. AI không có kết nối database. Tránh ghi thông tin riêng tư vào tên hoặc mô tả món.
4. Backend gọi Gemini một lần nếu có khóa và nhận diện được tiêu chí. Thời gian chờ kết nối là 2 giây, chờ đọc là 5 giây. Backend chỉ chấp nhận đủ số ID nguyên khác nhau trong danh sách đã gửi. Dữ liệu trả về app lấy từ danh sách của backend.
5. Nếu thiếu khóa, thiếu tiêu chí, Gemini hết hạn mức, gặp lỗi hoặc trả ID không hợp lệ, backend trả ngay món bán chạy. Bộ lọc ít cay vẫn áp dụng khi dự phòng.

## Kiểm thử

`mvn clean test` dùng Mockito, MockMvc và HTTP mô phỏng, không cần khóa AI. Để chạy thêm RecommendationSqlTest, tạo database PostgreSQL thử riêng, nạp [schema và ba món mẫu](../khaddo_fooddb.sql), đặt `RECOMMENDATION_TEST_DB_URL` thành JDBC URL của database đó cùng `DB_USERNAME`, `DB_PASSWORD` rồi chạy lại. Test thêm dữ liệu trong transaction và rollback khi kết thúc.
