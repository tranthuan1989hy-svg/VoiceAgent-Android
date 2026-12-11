# VoiceAgent Android 1.1

Trợ lý điều khiển điện thoại Android bằng giọng nói tiếng Việt. Ứng dụng được tối ưu giao diện gọn nhẹ cho điện thoại Samsung.

## Tính năng hiện có trong mã nguồn

- Nhận lệnh tiếng Việt bằng micro trong ứng dụng.
- Nhận câu gọi "Trợ lý" trong phiên nghe nền khi dịch vụ đang chạy.
- Hiển thị chấm sáng nổi trên màn hình; chạm để mở VoiceAgent.
- Mở Facebook, Zalo, Chrome, Messenger và YouTube.
- Điều hướng bằng Trợ năng: cuộn lên/xuống, quay lại, về màn hình chính, mở bảng thông báo/cài đặt nhanh, chạm nút theo nhãn hiển thị.
- Phản hồi bằng giọng nói tiếng Việt.
- Có màn hình soạn và xem lại nội dung; không tự gửi tin nhắn hoặc đăng bài.

## Cài đặt và cấp quyền trên Samsung

1. Cài APK và mở VoiceAgent.
2. Cho phép Microphone. Cho phép thông báo nếu Android hỏi.
3. Chạm nút trợ lý nổi trong ứng dụng và cấp quyền "Hiển thị trên ứng dụng khác".
4. Vào Cài đặt > Hỗ trợ > Ứng dụng đã cài đặt (tên mục có thể khác theo One UI) > VoiceAgent, bật dịch vụ Trợ năng khi bạn đồng ý.
5. Quay lại VoiceAgent, bật trợ lý. Khi hoạt động sẽ có thông báo foreground service và chấm sáng nổi.
6. Nói "Trợ lý" rồi đọc lệnh, ví dụ "mở Zalo", "cuộn xuống", "quay lại", "về màn hình chính".
7. Nói "tắt trợ lý" hoặc dùng nút Tắt nghe trong thông báo để dừng.

## Giới hạn cần biết

- Từ đánh thức dùng Android SpeechRecognizer, không phải mô hình wake-word ngoại tuyến chuyên dụng. Khả năng nhận "Trợ lý" liên tục phụ thuộc dịch vụ nhận dạng giọng nói, mạng, pin và chính sách nền của từng máy; không cam kết hoạt động tuyệt đối khi khóa màn hình.
- Android hiển thị chỉ báo micro khi ứng dụng đang nghe. Dịch vụ nghe nền tiêu thụ pin và có thể bị One UI giới hạn; có thể cần cho phép hoạt động nền trong cài đặt Pin.
- Thao tác Trợ năng chỉ thực hiện khi người dùng tự bật quyền. Một số màn hình/ứng dụng không cho phép tự động thao tác.
- Bản này chưa có kết nối ChatGPT/API và chưa tự đọc nội dung riêng tư.
- Không tự gửi tin nhắn, bình luận hoặc đăng bài. Cần có bước xem trước và xác nhận rõ ràng trước khi bổ sung bất kỳ hành động gửi nào.
- Không nhúng API key hoặc mật khẩu vào mã nguồn.

## Biên dịch

Repository có GitHub Actions để tạo APK debug:
- Vào tab Actions.
- Chọn "Build VoiceAgent APK".
- Mở lần chạy mới nhất thành công.
- Tải artifact "VoiceAgent-debug-apk" trong phần Artifacts.
