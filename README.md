# java-chat-system

Ứng dụng chat Java dùng JavaFX, TCP Socket và PostgreSQL.

## Chuẩn bị

- Cài JDK 17 và kiểm tra bằng `java -version`.
- Khởi động dịch vụ PostgreSQL trên máy.
- Chuẩn bị tài khoản PostgreSQL để tạo database và chạy script cài đặt.
- Dùng PowerShell tại thư mục gốc repo, nơi có `gradlew.bat`. Lần chạy đầu cần mạng để Gradle tải các thư viện.

```powershell
cd D:\yakuza\java-chat-system
```

Nếu clone repo ở đường dẫn khác, thay đường dẫn trên bằng thư mục clone của bạn.

## Tạo database và dữ liệu mẫu

Thực hiện một lần với database mới. Nếu đã có database được cài schema và seed, chuyển sang phần cấu hình.

Các lệnh sau dùng tài khoản PostgreSQL `postgres`, database `relay_chat`. `createdb` và `psql` cần có trong PATH. Khi được hỏi, nhập mật khẩu của tài khoản PostgreSQL.

```powershell
$env:PGCLIENTENCODING = 'UTF8'
createdb -U postgres relay_chat
psql -X -v ON_ERROR_STOP=1 -U postgres -d relay_chat -f Database/scripts/00_install.sql
psql -X -v ON_ERROR_STOP=1 -U postgres -d relay_chat -f Database/scripts/16_seed_demo.sql
```

Nếu PostgreSQL dùng host hoặc cổng khác mặc định, bổ sung `-h` và `-p` vào cả ba lệnh, rồi cập nhật URL JDBC tương ứng.

## Cấu hình backend

Tạo bản cấu hình riêng từ file mẫu nếu chưa có.

```powershell
if (!(Test-Path Backend/config/database.properties)) {
    Copy-Item Backend/config/database.properties.example Backend/config/database.properties
}
if (!(Test-Path Backend/config/mail.properties)) {
    Copy-Item Backend/config/mail.properties.example Backend/config/mail.properties
}
```

Mở hai file vừa tạo và điền thông tin của máy.

| File | Thông tin cần điền |
| --- | --- |
| `Backend/config/database.properties` | `db.url`, `db.username`, `db.password`. URL mặc định cho DB trên là `jdbc:postgresql://localhost:5432/relay_chat`. Dùng tài khoản có quyền truy cập schema `chat`. |
| `Backend/config/mail.properties` | Máy chủ SMTP, cổng, TLS, tài khoản gửi thư, mật khẩu SMTP và địa chỉ gửi. Cấu hình SMTP hoạt động cần thiết để thử đăng ký và khôi phục mật khẩu qua email. |

Nếu cài DB bằng tài khoản `postgres` như ví dụ trên, có thể dùng tài khoản đó để chạy thử cục bộ. File mẫu có `db.username=relay_app`, cần đổi sang tài khoản thực tế bạn đang dùng.

Backend mặc định đọc hai file này từ thư mục gốc repo. Có thể dùng biến môi trường `CHAT_DB_CONFIG` và `CHAT_MAIL_CONFIG` để trỏ tới file cấu hình khác. Giữ mật khẩu thật trong cấu hình riêng trên máy và chia sẻ các file `.example`.

## Chạy ứng dụng

Mở ba terminal PowerShell tại thư mục gốc repo. Mỗi terminal chạy một tiến trình riêng.

### Terminal 1 — Backend

```powershell
.\gradlew.bat :backend:run
```

Chờ dòng `Backend listening on port 8080`, rồi mở client. Giữ terminal backend chạy trong lúc sử dụng ứng dụng.

### Terminal 2 — User

```powershell
.\gradlew.bat :user-client:run
```

### Terminal 3 — Admin

```powershell
.\gradlew.bat :admin-client:run
```

Trên cùng máy, hai client mặc định kết nối tới `localhost:8080`. Để dừng ứng dụng, đóng cửa sổ client hoặc nhấn `Ctrl + C` trong terminal tương ứng. Dừng backend bằng `Ctrl + C` trong terminal backend.

## Cấu hình trợ lý LLM

Backend đọc ba biến môi trường dưới đây khi khởi động. Endpoint cần nhận JSON kiểu Chat Completions với `model`, `messages`, `stream=false`, `max_tokens` và trả văn bản tại `choices[0].message.content`.

```powershell
$env:LLM_API_URL = 'https://provider.example/v1/chat/completions'
$env:LLM_API_KEY = 'replace-with-your-api-key'
$env:LLM_MODEL = 'replace-with-your-model'
.\gradlew.bat :backend:run
```

Thay các giá trị mẫu bằng cấu hình nhà cung cấp của bạn. Backend dùng header `Authorization: Bearer …`, chờ kết nối tối đa 5 giây và giới hạn request 10 giây. Thiếu cấu hình, timeout hoặc lỗi nhà cung cấp được trả về trong phản hồi của thao tác trợ lý.

Request `ASSIST_DRAFT` cần token User đang hoạt động và payload gồm `mode` bằng `REWRITE` hoặc `SUGGEST`, cùng `text` là nháp dài tối đa 8.000 ký tự. Kết quả nằm ở `data.text`. Backend gửi nháp và chỉ dẫn xử lý tới nhà cung cấp. Client điều khiển việc áp dụng nháp và gửi tin.

## Tài khoản thử

Sau khi nạp `Database/scripts/16_seed_demo.sql`, dùng các tài khoản sau.

| Vai trò | Email | Mật khẩu ban đầu |
| --- | --- | --- |
| User | `alex.morgan@example.com` | `DemoPass123!` |
| User | `sophia.chen@example.com` | `DemoPass123!` |
| User | `marcus.johnson@example.com` | `DemoPass123!` |
| User | `sarah.connor@example.com` | `DemoPass123!` |
| Admin | `admin@relay.example` | `DemoPass123!` |

Nếu đã đổi mật khẩu, đăng nhập bằng mật khẩu mới. Để kiểm tra gửi thư thật, đăng ký bằng hộp thư mà bạn truy cập được.

## Lỗi thường gặp

### `Address already in use: bind`

Cổng backend đang được sử dụng. Nếu backend đã chạy ở terminal khác, tiếp tục mở client. Khi cần khởi động lại để nhận code mới, dừng backend cũ bằng `Ctrl + C` rồi chạy lại `:backend:run`.

Kiểm tra PID đang sử dụng cổng 8080 bằng PowerShell.

```powershell
netstat -ano -p tcp | Select-String ':8080\s'
```

Dòng `LISTENING` cho biết tiến trình đang giữ cổng. Xác định đúng ứng dụng của PID trước khi dừng tiến trình đó.

### Client báo không kết nối được backend

Kiểm tra terminal backend đã hiện dòng chờ kết nối, rồi đối chiếu host và cổng của client. Nếu đổi cổng, ví dụ `8081`, đặt biến này trong terminal backend trước khi chạy.

```powershell
$env:CHAT_SERVER_PORT = '8081'
.\gradlew.bat :backend:run
```

Tạo bản cấu hình client riêng từ `Frontend/config/client.properties.example`, sửa `port=8081`. Trong từng terminal client, đặt `CHAT_CLIENT_CONFIG` bằng đường dẫn tuyệt đối tới file đó trước khi chạy User hoặc Admin. Xem thêm hướng dẫn cấu hình kết nối giữa hai máy trong tài liệu backend.

### Backend không đọc được file cấu hình hoặc không truy cập được DB

Chạy lệnh từ thư mục gốc repo. Kiểm tra hai file cấu hình tồn tại, PostgreSQL đang hoạt động, URL/tài khoản/mật khẩu đúng và database đã có schema `chat`.

## Tài liệu và kiểm thử

Chạy bộ test tự động từ thư mục gốc repo.

```powershell
.\gradlew.bat test
```

Các bước bật kiểm thử PostgreSQL và chạy nghiệm thu giao diện/SMTP được mô tả trong tài liệu backend.

- [Hướng dẫn backend và nghiệm thu](Backend/README.md)
- [Biên bản nghiệm thu V2-03](docs/acceptance/V2-03.md)
- [Kết quả kiểm tra backend V2-05](docs/acceptance/V2-05.md)

User Client đã nối backend cho bạn bè, presence, chat riêng và tạo nhóm của V2-05. Dữ liệu tự đồng bộ mỗi khoảng 1 giây, heartbeat mỗi khoảng 5 giây. Có thể mở hai User Client bằng hai terminal cùng chạy `:user-client:run`, đăng nhập hai tài khoản seed để kiểm tra. DB cũ cần chạy `Database/scripts/18_conversation_description.sql` trước khi khởi động backend; các file cài mới/cập nhật tổng hợp đã bao gồm migration này. Các thao tác quản trị nhóm chưa có API được thông báo rõ trong giao diện.
