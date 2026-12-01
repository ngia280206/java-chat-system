# Kết quả kiểm thử tài khoản, phân quyền và hộp thư thật

## 1. Thông tin kiểm thử

- Kiểm thử đăng ký, đăng nhập, cập nhật hồ sơ, đổi mật khẩu, trạng thái tài khoản và phân quyền User/Admin.
- Kiểm thử khôi phục mật khẩu qua hộp thư thật và đăng nhập bằng mật khẩu được gửi.
- Backend, User Client và Admin Client kết nối với cơ sở dữ liệu PostgreSQL; sử dụng tài khoản thử từ `Database/scripts/16_seed_demo.sql` và tài khoản mới có hộp thư kiểm thử truy cập được.
- Tham chiếu [ACCEPTANCE_MATRIX.md](../ACCEPTANCE_MATRIX.md) (U1–U5, A1c) và [TEST_DATA.md](../TEST_DATA.md).
- Mật khẩu, thông tin SMTP và địa chỉ hộp thư cá nhân không được đưa vào báo cáo.

## 3. Kết quả thực thi

| ID | Trường hợp kiểm thử | Kết quả mong đợi | Kết quả thực tế | Trạng thái |
|---|---|---|---|---|
| TC-01 | Đăng ký tài khoản mới | Tạo tài khoản thành công; có thể đăng nhập sau khi mở lại ứng dụng | Đăng ký và đăng nhập thành công sau khi sửa cấu hình kết nối DB; tài khoản vẫn sử dụng được sau khi mở lại User Client | PASS |
| TC-02 | Đăng ký trùng email | Hệ thống từ chối đăng ký trùng | Đăng ký trùng bị từ chối | PASS |
| TC-03 | Đăng nhập sai mật khẩu | Không cho phép đăng nhập | Hệ thống từ chối đăng nhập | PASS |
| TC-04 | Đăng nhập đúng mật khẩu | Đăng nhập và truy cập giao diện User thành công | Đăng nhập thành công | PASS |
| TC-05 | Cập nhật hồ sơ và kiểm tra lưu trữ | Các trường được hỗ trợ có thể cập nhật và dữ liệu được giữ lại sau khi mở lại ứng dụng | Cập nhật và lưu trữ hoạt động; username và bio không thể chỉnh sửa | PASS có ghi chú |
| TC-06 | Đổi mật khẩu với mật khẩu hiện tại sai | Từ chối yêu cầu đổi mật khẩu | Hệ thống từ chối | PASS |
| TC-07 | Đổi mật khẩu hợp lệ | Đổi mật khẩu thành công; mật khẩu cũ không còn sử dụng được, mật khẩu mới sử dụng được | Luồng đổi mật khẩu hoạt động đúng | PASS |
| TC-08 | Đăng nhập bằng tài khoản bị khóa | Không cấp quyền đăng nhập cho tài khoản bị khóa | Đăng nhập bị từ chối; thông báo chung về email hoặc mật khẩu không hợp lệ | PASS có ghi chú |
| TC-09 | Đăng nhập sau khi mở khóa tài khoản | Tài khoản hoạt động trở lại và đăng nhập được | Đăng nhập thành công | PASS |
| TC-10 | Dùng tài khoản User đăng nhập Admin Client | Từ chối truy cập giao diện Admin | Tài khoản User không được cấp quyền Admin | PASS |
| TC-11 | Dùng tài khoản Admin đăng nhập Admin Client | Đăng nhập và truy cập giao diện quản trị thành công | Đăng nhập Admin thành công | PASS |
| TC-12 | Khôi phục mật khẩu qua hộp thư thật | Nhận thư chứa mật khẩu mới và đăng nhập lại thành công | Luồng khôi phục qua email và đăng nhập lại hoạt động theo xác nhận của người kiểm thử | PASS |

**Tổng hợp:** 12/12 trường hợp đã được kiểm thử; 11 PASS, 1 PASS có ghi chú; không có lỗi chức năng cốt lõi còn tồn đọng trong phạm vi V2-04. PASS có ghi chú nghĩa là luồng chính đạt yêu cầu kiểm thử, nhưng có hạn chế hoặc vấn đề trải nghiệm cần theo dõi. Không đồng nghĩa với việc mọi trường hồ sơ đều có thể chỉnh sửa.

## 4. Các bước tái hiện kiểm thử

| ID | Các bước thực hiện |
|---|---|
| TC-01 | Mở User Client → Register → nhập thông tin hợp lệ với email chưa đăng ký → tạo tài khoản → đăng nhập → đóng và mở lại User Client → đăng nhập bằng mật khẩu hiện hành. |
| TC-02 | Mở Register → nhập email đã tồn tại và các thông tin hợp lệ → gửi yêu cầu đăng ký. |
| TC-03 | Mở Login → nhập email tài khoản hợp lệ và mật khẩu sai → đăng nhập. |
| TC-04 | Nhập email và mật khẩu hợp lệ → đăng nhập → kiểm tra giao diện User. |
| TC-05 | Đăng nhập → Profile → thay đổi các trường được hỗ trợ (tên hiển thị, địa chỉ, ngày sinh, giới tính) → lưu → mở lại ứng dụng và kiểm tra dữ liệu. Kiểm tra khả năng sửa username và bio. |
| TC-06 | Đăng nhập → Settings → Change Password → nhập mật khẩu hiện tại sai và mật khẩu mới hợp lệ → gửi yêu cầu. |
| TC-07 | Mở Change Password → nhập mật khẩu hiện tại đúng, mật khẩu mới hợp lệ và xác nhận → lưu → đăng xuất → thử đăng nhập bằng mật khẩu cũ và mới. |
| TC-08 | Đặt tài khoản thử về trạng thái `LOCKED` trong PostgreSQL → mở User Client → thử đăng nhập bằng thông tin hợp lệ → quan sát thông báo. |
| TC-09 | Đưa tài khoản thử về trạng thái `ACTIVE` → đăng nhập lại bằng thông tin hợp lệ. |
| TC-10 | Mở Admin Client → nhập thông tin đăng nhập hợp lệ của User → kiểm tra việc từ chối truy cập. |
| TC-11 | Mở Admin Client → nhập thông tin tài khoản Admin hợp lệ → kiểm tra giao diện quản trị. |
| TC-12 | Đăng xuất → Forgot Password → nhập email đã đăng ký và có thể truy cập → gửi yêu cầu → kiểm tra thư `Password Reset` trong hộp thư thật → thử mật khẩu cũ và đăng nhập bằng mật khẩu mới được gửi. |

Đối với TC-08 và TC-09, có thể chuẩn bị trạng thái tài khoản trên **cơ sở dữ liệu kiểm thử** bằng SQL:

```sql
UPDATE chat.users
SET status = 'LOCKED'
WHERE username = 'sophia.chen' AND status = 'ACTIVE'
RETURNING username, status;

-- Thực hiện TC-08 trước khi mở khóa.

UPDATE chat.users
SET status = 'ACTIVE'
WHERE username = 'sophia.chen' AND status = 'LOCKED'
RETURNING username, status;

-- Thực hiện TC-09.
```

Phạm vi này xác nhận backend thực thi trạng thái khóa khi đăng nhập, không xác nhận chức năng khóa/mở khóa từ giao diện quản lý người dùng của Admin. Tại phiên bản mã nguồn được rà soát, chức năng quản lý người dùng Admin còn sử dụng `InMemoryAdminService`.

## 5. Vấn đề và ghi chú

### OBS-01 — Thông báo khi đăng nhập bằng tài khoản bị khóa

- **Liên quan:** TC-08.
- **Mức độ:** Thấp (trải nghiệm người dùng).
- **Tái hiện:** Đặt tài khoản thử ở trạng thái `LOCKED`, nhập email và mật khẩu đúng tại màn hình Login, nhấn đăng nhập.
- **Thực tế:** Hệ thống từ chối đăng nhập nhưng trả về thông báo chung `Invalid email or password.`
- **Mong muốn:** Sau khi xác minh thông tin đăng nhập hợp lệ, cung cấp thông báo phù hợp, ví dụ `Your account has been locked. Please contact an administrator.`
- **Nguyên nhân theo mã nguồn:** `AuthService.login()` sử dụng cùng thông báo cho tài khoản không tồn tại và tài khoản không ở trạng thái `ACTIVE`.
- **Đề xuất:** Chỉ thông báo trạng thái khóa sau khi xác minh mật khẩu, tránh tiết lộ sự tồn tại hoặc trạng thái tài khoản khi thông tin đăng nhập sai.
- **Kết luận:** Không ảnh hưởng kết quả kiểm thử phân quyền/trạng thái tài khoản; cần cải thiện phản hồi giao diện.

### LIM-01 — Không thể chỉnh sửa username

- **Liên quan:** TC-05.
- **Tái hiện:** Đăng nhập → Profile → thử chỉnh sửa trường username.
- **Thực tế:** Trường username ở trạng thái chỉ đọc.
- **Nguyên nhân theo mã nguồn:** Frontend đặt `usernameField.setEditable(false)`; backend không hỗ trợ cập nhật username trong luồng `UPDATE_PROFILE` hiện tại.
- **Đề xuất:** Xác nhận quy định nghiệp vụ về tính bất biến của username trước khi thay đổi thiết kế hoặc mở issue phát triển.
- **Kết luận:** Hạn chế triển khai hiện tại, chưa kết luận là lỗi vi phạm yêu cầu.

### LIM-02 — Không thể chỉnh sửa bio

- **Liên quan:** TC-05.
- **Tái hiện:** Đăng nhập → Profile → thử chỉnh sửa trường bio.
- **Thực tế:** Trường bio ở trạng thái chỉ đọc.
- **Nguyên nhân theo mã nguồn:** Frontend đặt `bioField.setEditable(false)`; backend không hỗ trợ cập nhật bio trong luồng `UPDATE_PROFILE` hiện tại.
- **Đề xuất:** Xác nhận bio có thuộc phạm vi nghiệp vụ bắt buộc hay không; nếu có, bổ sung hỗ trợ đồng bộ từ giao diện đến backend và cơ sở dữ liệu.
- **Kết luận:** Hạn chế triển khai hiện tại; các trường hồ sơ được hỗ trợ vẫn lưu trữ thành công.