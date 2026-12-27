# Google OAuth 2.0

## Luồng đăng nhập

FE mở `GET /oauth2/authorization/google`. Spring Security quản lý OAuth state và callback. BE chỉ chấp nhận OIDC token có `email_verified=true`, tìm tài khoản theo email đã xác minh, từ chối tài khoản bị vô hiệu hóa và không sửa hồ sơ hoặc quyền của tài khoản cũ.

Khi chưa có tài khoản, BE tạo user mới với mật khẩu ngẫu nhiên được BCrypt mã hóa và quyền USER. BE giữ JWT hiện tại trong cookie HttpOnly, Secure và ngắn hạn rồi chuyển trình duyệt tới `/auth/google/callback`. FE gửi `POST /api/auth/google/exchange` kèm cookie để nhận response JWT hiện tại. JWT không xuất hiện trên URL. API thường vẫn dùng `Authorization: Bearer` như trước.

## Biến môi trường backend

| Biến | Giá trị |
|---|---|
| `GOOGLE_CLIENT_ID` | OAuth Client ID do chủ dự án tạo trong Google Cloud Console |
| `GOOGLE_CLIENT_SECRET` | OAuth Client Secret do chủ dự án tạo |
| `FRONTEND_BASE_URL` | Origin FE, ví dụ `http://localhost:5173` khi chạy local |
| `OAUTH2_COOKIE_SECURE` | `false` khi FE/BE local dùng HTTP; `true` trên Railway/HTTPS |
| `CORS_ALLOWED_ORIGINS` | Origin FE chính xác, không có dấu `/` cuối |

OAuth Google chỉ được bật khi cả Client ID và Client Secret đã có. Không commit các giá trị này và không thêm chúng vào `.env` của frontend.

## Google Cloud Console

Tạo OAuth Client loại Web application. Thêm Authorized JavaScript origin của FE, ví dụ `http://localhost:5173` và origin FE production. Thêm Authorized redirect URI của BE:

- Local: `http://localhost:8090/login/oauth2/code/google`
- Railway: `https://<backend-domain>/login/oauth2/code/google`

`server.forward-headers-strategy=framework` giúp Spring dựng callback URL bằng host và HTTPS của Railway proxy.

## Chạy local

Trong PowerShell, đặt các biến thật trong terminal hiện tại, không ghi chúng vào source:

```powershell
$env:GOOGLE_CLIENT_ID = Read-Host "Google Client ID"
$env:GOOGLE_CLIENT_SECRET = Read-Host "Google Client Secret" -MaskInput
$env:FRONTEND_BASE_URL = "http://localhost:5173"
$env:OAUTH2_COOKIE_SECURE = "false"
$env:CORS_ALLOWED_ORIGINS = "http://localhost:5173"
mvn spring-boot:run
```

Chạy FE với `npm run dev`, mở `/login`, rồi chọn **Đăng nhập bằng Google**. Kiểm tra tạo user mới, đăng nhập lại bằng cùng email, tài khoản bị vô hiệu hóa, hủy consent và đăng nhập email/mật khẩu cũ.

## Railway

Trong Variables của service backend, đặt Client ID, Client Secret, `FRONTEND_BASE_URL` thành origin FE production, `OAUTH2_COOKIE_SECURE=true` và thêm origin FE vào `CORS_ALLOWED_ORIGINS`. Khai báo redirect URI chứa public domain backend trong Google Cloud Console. Không cần đổi database hoặc chạy migration.

Chưa thể kiểm thử trao đổi thật với Google nếu chưa có OAuth credentials do chủ dự án quản lý.
