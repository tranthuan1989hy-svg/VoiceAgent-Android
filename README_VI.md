# VoiceAgent Android V1 (bản khung thử nghiệm)

## Hiện có
- Ứng dụng Android Java, package `com.voiceagent.app`.
- Nhận lệnh tiếng Việt bằng nút micro.
- Mở Facebook, Zalo, Chrome, Messenger, YouTube nếu đã cài.
- Ô soạn nội dung và hộp thoại xác nhận.
- Trang cài đặt quyền Accessibility để chuẩn bị cho điều khiển giao diện.

## Chưa có trong V1
- Chưa kết nối GPT API.
- Chưa tự đọc tin nhắn riêng tư.
- Chưa tự điền/gửi tin nhắn, bình luận hay đăng bài.
- Chưa có wake-word chạy nền; dùng Bixby để mở VoiceAgent.
- Chưa có APK đã biên dịch/kiểm thử.

## Mở bằng Android Studio
1. Tạo repository GitHub mới, ví dụ `VoiceAgent-Android`.
2. Tải ZIP này và giải nén.
3. Mở thư mục gốc trong Android Studio.
4. Chờ Gradle Sync, sau đó Build > Build APK(s).
5. Cài APK lên Samsung và cấp quyền Microphone.
6. Chỉ bật Accessibility khi bạn hiểu quyền này cho phép ứng dụng đọc cấu trúc giao diện.

## Lưu ý an toàn
Bản V1 không tự gửi nội dung. Trước khi bổ sung thao tác gửi, cần có màn hình xem trước, xác nhận rõ ràng cho từng nội dung và kiểm tra đúng người nhận/đúng nơi đăng. Không lưu API key trong mã nguồn hoặc GitHub.
