# VoiceAgent Android 1.2 – Local AI / Offline-first

Trợ lý điều khiển Android bằng giọng nói tiếng Việt. Phiên bản 1.2 bổ sung nền tảng AI cục bộ LiteRT-LM; không cần OpenAI API key, không gọi dịch vụ AI trả phí.

## Tính năng đã có trong mã nguồn

- Biểu tượng nổi có thể kéo thả; chạm để mở cửa sổ nghe lệnh.
- Lệnh điều khiển Android hiện có: mở Facebook/Zalo/Chrome/Messenger/YouTube, vuốt ngang, cuộn lên/xuống, chạm theo nhãn, nhập văn bản, quay lại, về Home, mở thông báo/cài đặt nhanh, đọc cây Accessibility.
- Ưu tiên SpeechRecognizer chạy trên thiết bị khi Android hỗ trợ; yêu cầu ưu tiên nhận dạng ngoại tuyến.
- Tìm web miễn phí bằng cách mở Google Search trong trình duyệt khi có Internet. VoiceAgent không tự trích xuất hay tóm tắt kết quả trang web ở phiên bản này.
- Tích hợp LiteRT-LM để chạy mô hình ngôn ngữ cục bộ; khi mô hình được cài, các câu hỏi không khớp lệnh điều khiển sẽ được gửi tới mô hình trên điện thoại.
- Không có OpenAI API key, không có máy chủ riêng, không phát sinh phí theo lượt AI.
- Không tự gửi tin nhắn, bình luận hoặc đăng bài.

## Cài bộ não AI cục bộ

1. Cài APK VoiceAgent 1.2 và cấp quyền Microphone, hiển thị trên ứng dụng khác; bật Trợ năng nếu muốn điều khiển ứng dụng.
2. Mở trang mô hình [Gemma 3 1B IT – LiteRT Community](https://huggingface.co/litert-community/Gemma3-1B-IT), đăng nhập Hugging Face và chấp nhận điều khoản giấy phép Gemma (nếu được yêu cầu).
3. Khởi động VoiceAgent, kết nối Wi-Fi và nói: **“Trợ lý, tải bộ não AI”**.
4. Android Download Manager sẽ tải tệp mô hình đã lượng tử hóa khoảng 529 MB vào vùng lưu trữ riêng của VoiceAgent. Nên đảm bảo còn ít nhất 1.5–2 GB dung lượng trống.
5. Khi tải xong, nói một câu hỏi bất kỳ. VoiceAgent sẽ khởi tạo mô hình lần đầu; lần đầu có thể mất thời gian.
6. Sau khi mô hình được tải, có thể hỏi đáp ngoại tuyến; không cần mạng cho suy luận văn bản.

Mô hình được phân phối bởi LiteRT Community trên Hugging Face. Người dùng cần tự chấp nhận giấy phép Gemma trước khi tải. Việc tải mô hình cần Internet và dung lượng dữ liệu; hãy dùng Wi-Fi.

## Ví dụ câu lệnh

- “Trợ lý, mở Zalo.”
- “Trợ lý, cuộn xuống.”
- “Trợ lý, vuốt sang trái.”
- “Trợ lý, đọc màn hình.”
- “Trợ lý, tìm kiếm tin tức công nghệ mới nhất.”
- “Trợ lý, giải thích cho tôi AI cục bộ là gì.”

## Giới hạn quan trọng

- Mô hình Gemma 3 1B là mô hình nhỏ chạy trên thiết bị, không mạnh ngang GPT hiện tại. Khả năng tiếng Việt, suy luận và độ chính xác cần kiểm thử thực tế trên Samsung S22 Ultra 12 GB.
- Tích hợp hiện tại là hỏi đáp văn bản cục bộ và mở trang tìm kiếm web. Chưa có khả năng GPT-vision đầy đủ, chưa tự đọc hiểu trang web sau khi mở, chưa có agent tự lập kế hoạch và thực thi chuỗi thao tác dựa trên suy luận của mô hình.
- Lệnh điều khiển hiện vẫn có các quy tắc cơ bản; mô hình cục bộ hiện chưa được cấp quyền gọi công cụ thao tác điện thoại. Cần phát triển lớp tool-calling có kiểm soát và xác minh kết quả ở giai đoạn tiếp theo.
- Nhận dạng giọng nói ngoại tuyến phụ thuộc việc điện thoại đã cài gói nhận dạng tiếng Việt offline. Nếu không có gói này, Android có thể không nhận được tiếng Việt khi mất mạng.
- Android giới hạn microphone nền và có thể dừng nghe khi khóa màn hình/tiết kiệm pin. Không cam kết wake word luôn hoạt động.
- Quyền Trợ năng có thể đọc nội dung hiển thị và thao tác trên màn hình. Chỉ bật khi hiểu rõ và đồng ý.
- Hành động gửi tin nhắn, đăng bài, xóa dữ liệu hoặc giao dịch không được tự động thực hiện.

## Biên dịch APK

GitHub Actions tự chạy khi có commit lên nhánh main:
1. Mở tab Actions của repository.
2. Chọn lần chạy mới nhất có trạng thái thành công.
3. Tải artifact `VoiceAgent-debug-apk`.

APK hiện là bản debug để thử nghiệm, chưa phải bản phát hành ký số.
