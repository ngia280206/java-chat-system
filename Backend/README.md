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

**Hợp đồng tài khoản.** Mỗi dòng TCP là một JSON UTF-8. Request chứa `requestId/type/token/payload`, response chứa `requestId/success/data/errorCode/message`. `LOGIN` và `ADMIN_LOGIN` trả token và user; server kiểm tra quyền ADMIN trước khi cấp token cho Admin. Một lần xác thực thành công ghi một dòng `login_history`. Lần đăng nhập thành công đầu tiên của mỗi tiến trình client gửi `APP_OPEN`. Token có hạn một giờ, đăng xuất thu hồi token. Khôi phục gửi mật khẩu mới qua SMTP, rollback hash khi SMTP từ chối và thu hồi các phiên sau khi đổi thành công.

**Backend V2-05.** `RequestRouter` xử lý thêm các request bạn bè, chat, nhóm và presence theo `checklist/ISSUE_25_CHECKLIST.md`. Danh tính người gọi lấy từ token; không nhận actor/sender ID từ payload. Tin nhắn, quan hệ và nhóm lưu trong PostgreSQL. User Client đã nối remote service và polling cho phần bạn bè, chat và tạo nhóm của checklist.

DB đã cài schema trước V2-05 cần chạy migration sau trước khi khởi động backend:

```powershell
psql -X -v ON_ERROR_STOP=1 -U postgres -d relay_chat -f Database/scripts/18_conversation_description.sql
```

File này thêm cột mô tả nhóm và chạy lại được. Các đường `00_install.sql`, `INSTALL_NEW_DATABASE.sql`, `UPDATE_EXISTING_DATABASE.sql` đã bao gồm migration.

Sau `LOGIN`, client gửi `PRESENCE_HEARTBEAT` khoảng 5 giây một lần; backend dùng TTL 30 giây. `PRESENCE_OFFLINE` chỉ dừng heartbeat của phiên đó. Logout thu hồi token và phiên bị thu hồi không còn được tính online. Socket đóng sau mỗi request không làm user offline nếu heartbeat còn hiệu lực.

`MESSAGES` nhận `conversationId`, `limit` từ 1–200 (mặc định 50), và một trong `beforeSequence`/`afterSequence`. Bỏ cả hai để lấy lịch sử gần nhất. Response chứa `messages` tăng dần theo sequence và `more`; tiếp tục tải bằng sequence đầu trang lịch sử hoặc sequence cuối trang polling. `MESSAGE_CLEAR` trả `clearedThroughSequence`. Mô tả nhóm có thể bỏ qua hoặc null; nhóm mới cần ít nhất một thành viên khác người tạo.

**Kiểm thử.** Chạy `.\gradlew.bat test`. Để bật test repository trên PostgreSQL thật, đặt `CHAT_TEST_DB_CONFIG` trỏ tới cấu hình của DB thử đã cài schema. Mỗi test rollback khi kết thúc.

Xem [biên bản nghiệm thu](../docs/acceptance/V2-03.md).

Kiểm tra riêng backend V2-05:

```powershell
$env:CHAT_TEST_DB_CONFIG = 'D:\path\to\test-database.properties'
.\gradlew.bat :backend:test
```

DB thử cần cài schema hiện tại, gồm migration 18. Test repository mới giữ các commit trong transaction kiểm thử, kiểm tra deferred constraint và rollback dữ liệu khi kết thúc. Xem [kết quả kiểm tra V2-05](../docs/acceptance/V2-05.md) cho kết quả backend và kiểm tra hai cửa sổ JavaFX với PostgreSQL.
