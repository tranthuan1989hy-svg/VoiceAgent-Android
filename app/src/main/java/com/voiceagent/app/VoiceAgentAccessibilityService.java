package com.voiceagent.app;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;

/*
 * V1: chỉ quan sát cây giao diện đang hiển thị khi người dùng bật Accessibility.
 * Chưa tự bấm nút Gửi/Đăng. Mọi thao tác gửi phải qua màn hình xác nhận của ứng dụng.
 */
public class VoiceAgentAccessibilityService extends AccessibilityService {
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        // Điểm mở rộng cho phiên bản sau: đọc nhãn nút/trường nhập đang hiển thị
        // và chỉ thực hiện hành động không nhạy cảm sau khi người dùng yêu cầu.
    }
    @Override public void onInterrupt() {}
}
