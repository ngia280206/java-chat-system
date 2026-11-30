# Chạy User và Admin với PostgreSQL

Dùng JDK 17, PostgreSQL và Gradle Wrapper ở gốc repo. Tạo database thử trống, sau đó nạp schema và tài khoản mẫu bằng PowerShell:

```powershell
$env:PGCLIENTENCODING = 'UTF8'
createdb -U postgres relay_chat
psql -X -v ON_ERROR_STOP=1 -U postgres -d relay_chat -f Database/scripts/00_install.sql
psql -X -v ON_ERROR_STOP=1 -U postgres -d relay_chat -f Database/scripts/16_seed_demo.sql
```

Nếu chưa có cấu hình riêng, sao chép hai file `Backend/config/*.properties.example` sang tên tương ứng bỏ `.example`. Điền tài khoản PostgreSQL và SMTP của máy. Có thể đặt `CHAT_DB_CONFIG` và `CHAT_MAIL_CONFIG` trỏ tới đường dẫn tuyệt đối. Mật khẩu PostgreSQL và SMTP chỉ lưu trên máy. Nếu từng dùng thông tin thật trong bản đã commit trước đây, cần thay các mật khẩu đó.

Từ thư mục gốc, chạy mỗi lệnh ở một terminal:

```powershell
.\gradlew.bat :backend:run
.\gradlew.bat :user-client:run
.\gradlew.bat :admin-client:run
```

Hai client mặc định dùng TCP loopback cổng 8080. Để đổi cổng, đặt `CHAT_SERVER_PORT` và trỏ `CHAT_CLIENT_CONFIG` tới bản sao của `Frontend/config/client.properties.example`. Khi chạy giữa hai máy, bật `CHAT_SERVER_TLS=true` và `tls=true` phía client, cấu hình keystore/truststore JSSE và dùng hostname khớp chứng chỉ.

| Tài khoản seed | Email | Mật khẩu thử |
| --- | --- | --- |
| User | alex.morgan@example.com, sophia.chen@example.com, marcus.johnson@example.com, sarah.connor@example.com | DemoPass123! |
| Admin | admin@relay.example | DemoPass123! |

Seed dùng địa chỉ ví dụ. Để nhận thư từ SMTP thật, đăng ký địa chỉ hộp thư thử mà bạn quản lý.

**Hợp đồng tài khoản.** Mỗi dòng TCP là một JSON UTF-8. Request chứa `requestId/type/token/payload`, response chứa `requestId/success/data/errorCode/message`. `LOGIN` và `ADMIN_LOGIN` trả token và user; server kiểm tra quyền ADMIN trước khi cấp token cho Admin. Một lần xác thực thành công ghi một dòng `login_history`. Lần đăng nhập thành công đầu tiên của mỗi tiến trình client gửi `APP_OPEN`. Token có hạn một giờ, đăng xuất thu hồi token. Khôi phục gửi mật khẩu mới qua SMTP, rollback hash khi SMTP từ chối và thu hồi các phiên sau khi đổi thành công. Dashboard quản trị, chat và chức năng xã hội vẫn dùng dữ liệu V1; nhật ký tài khoản nằm trong PostgreSQL.

**Kiểm thử.** Chạy `.\gradlew.bat test`. Để bật test repository trên PostgreSQL thật, đặt `CHAT_TEST_DB_CONFIG` trỏ tới cấu hình của DB thử đã cài schema. Mỗi test rollback khi kết thúc.

**Nghiệm thu giao diện, SMTP và dữ liệu sau khi mở lại** cần Python 3.9+, `psql` trong PATH (hoặc biến `PSQL`) và tài khoản PostgreSQL có quyền CREATEDB:

```powershell
python Backend/scripts/account_acceptance.py
```

Script tạo database tạm, khởi động backend và hộp thư SMTP trên loopback, chạy User hai lần bằng hai JVM, chạy Admin, kiểm tra số dòng nhật ký rồi dọn database. Xem [biên bản nghiệm thu](../docs/acceptance/V2-03.md).
