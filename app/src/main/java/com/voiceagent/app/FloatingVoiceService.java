package com.voiceagent.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.app.DownloadManager;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Environment;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Vibrator;
import android.os.VibrationEffect;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.Toast;
import android.widget.TextView;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Locale;
import org.json.JSONObject;

public class FloatingVoiceService extends Service {
    private static final String CHANNEL = "voiceagent_listening";
    private static final int NOTIFICATION_ID = 7301;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private WindowManager windowManager;
    private View glowDot;
    private TextView robotBadge;
    private boolean usingOnDeviceRecognizer = false;
    private boolean preferOnDeviceRecognizer = true;
    private boolean listening = false;
    private boolean armed = false;
    private long armedUntil = 0L;
    private boolean destroyed = false;
    private long lastSpokenAt = 0L;
    private float touchDownX, touchDownY;
    private int windowStartX, windowStartY;
    private boolean dragged = false;

    @Override public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        startForeground(NOTIFICATION_ID, buildNotification());
        tts = new TextToSpeech(this, result -> {
            if (tts != null && result == TextToSpeech.SUCCESS) tts.setLanguage(new Locale("vi", "VN"));
        });
        showGlowIndicator();
        beginRecognition();
        if (!VoiceAgentAccessibilityService.isReady()) {
            showToast("Muốn chạm, vuốt và cuộn ứng dụng khác: hãy bật VoiceAgent trong Cài đặt > Trợ năng > Ứng dụng đã cài đặt.");
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP_VOICE_AGENT".equals(intent.getAction())) stopSelf();
        return START_STICKY;
    }
    @Override public IBinder onBind(Intent intent) { return null; }

    private int dp(float value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "VoiceAgent đang nghe", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Thông báo khi trợ lý giọng nói đang bật.");
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    private Notification buildNotification() {
        Intent stop = new Intent(this, FloatingVoiceService.class);
        stop.setAction("STOP_VOICE_AGENT");
        PendingIntent pending = PendingIntent.getService(this, 9, stop,
            PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        return b.setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("VoiceAgent đang hoạt động")
            .setContentText("Nói 'Trợ lý' hoặc chạm biểu tượng nổi để ra lệnh.")
            .setOngoing(true).addAction(android.R.drawable.ic_media_pause, "Tắt nghe", pending).build();
    }

    private void showGlowIndicator() {
        if (Build.VERSION.SDK_INT >= 23 && !android.provider.Settings.canDrawOverlays(this)) return;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        TextView dot = new TextView(this);
        dot.setText("🤖");
        dot.setTextSize(25);
        dot.setGravity(Gravity.CENTER);
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(0xFF123B4A);
        shape.setStroke(dp(2), 0xFF58F5DF);
        dot.setBackground(shape);
        dot.setElevation(dp(12));
        dot.setContentDescription("Robot VoiceAgent. Chạm để nói lệnh; nói Trợ lý để gọi bằng giọng nói.");
        robotBadge = dot;
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
            dp(42), dp(42),
            Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.END; p.x = dp(12); p.y = dp(120);
        dot.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    touchDownX = event.getRawX(); touchDownY = event.getRawY();
                    windowStartX = p.x; windowStartY = p.y; dragged = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = event.getRawX() - touchDownX;
                    float dy = event.getRawY() - touchDownY;
                    if (Math.abs(dx) + Math.abs(dy) > dp(7)) dragged = true;
                    if (dragged) {
                        p.x = Math.max(0, windowStartX - (int) dx);
                        p.y = Math.max(0, windowStartY + (int) dy);
                        try { windowManager.updateViewLayout(dot, p); } catch (Exception ignored) { }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (!dragged) {
                        armed = true; armedUntil = System.currentTimeMillis() + 20000L;
                        vibrateWake();
                        setRobotState("armed");
                        if (!listening) beginRecognition();
                        speak("Tôi đang nghe. Bạn hãy nói yêu cầu.");
                        showToast("Đang nghe lệnh trong 20 giây.");
                    }
                    return true;
            }
            return true;
        });
        try {
            windowManager.addView(dot, p); glowDot = dot;
            AlphaAnimation pulse = new AlphaAnimation(0.68f, 1.0f);
            pulse.setDuration(850); pulse.setRepeatMode(Animation.REVERSE); pulse.setRepeatCount(Animation.INFINITE);
            dot.startAnimation(pulse);
        } catch (Exception ignored) { }
    }

    private void beginRecognition() {
        if (destroyed || listening) return;
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            showToast("Điện thoại chưa hỗ trợ nhận diện giọng nói tiếng Việt.");
            speak("Điện thoại chưa hỗ trợ nhận diện giọng nói.");
            return;
        }
        try {
            if (recognizer != null) { recognizer.destroy(); recognizer = null; }
            usingOnDeviceRecognizer = Build.VERSION.SDK_INT >= 31
                && preferOnDeviceRecognizer && SpeechRecognizer.isOnDeviceRecognitionAvailable(this);
            if (usingOnDeviceRecognizer) {
                recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(this);
            } else {
                recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            }
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(android.os.Bundle p) {
                    listening = true;
                    if (!armed) setRobotState("listening");
                }
                @Override public void onBeginningOfSpeech() { }
                @Override public void onRmsChanged(float v) { }
                @Override public void onBufferReceived(byte[] b) { }
                @Override public void onEndOfSpeech() { listening = false; }
                @Override public void onError(int e) {
                    listening = false;
                    // Some Samsung/Google speech services advertise on-device support but do not
                    // have a Vietnamese offline pack. Fall back once to the normal recognizer.
                    if (usingOnDeviceRecognizer) {
                        preferOnDeviceRecognizer = false;
                        usingOnDeviceRecognizer = false;
                        setRobotState("idle");
                        scheduleRestart(350);
                    } else {
                        setRobotState("idle");
                        scheduleRestart(1500);
                    }
                }
                @Override public void onResults(android.os.Bundle r) {
                    listening = false;
                    ArrayList<String> a = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (a != null && !a.isEmpty()) processPhrase(a.get(0));
                    scheduleRestart(700);
                }
                @Override public void onPartialResults(android.os.Bundle b) { }
                @Override public void onEvent(int t, android.os.Bundle b) { }
            });
            Intent request = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            request.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN");
            request.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "vi-VN");
            request.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            request.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
            request.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
            request.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, usingOnDeviceRecognizer);
            recognizer.startListening(request);
        } catch (Exception e) { listening = false; scheduleRestart(1800); }
    }

    private void vibrateWake() {
        try {
            Vibrator vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (vibrator == null || !vibrator.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26)
                vibrator.vibrate(VibrationEffect.createOneShot(85, VibrationEffect.DEFAULT_AMPLITUDE));
            else vibrator.vibrate(85);
        } catch (Exception ignored) { }
    }

    private void setRobotState(String state) {
        if (robotBadge == null) return;
        int fill = "working".equals(state) ? 0xFF6B3F12 :
            ("armed".equals(state) ? 0xFF145A50 :
            ("listening".equals(state) ? 0xFF123B4A : 0xFF18304A));
        int stroke = "working".equals(state) ? 0xFFFFC46B :
            ("armed".equals(state) ? 0xFF8BFFE9 : 0xFF58F5DF);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(fill);
        bg.setStroke(dp(2), stroke);
        robotBadge.setBackground(bg);
        robotBadge.setAlpha("working".equals(state) ? 1.0f : 0.92f);
        if ("working".equals(state)) robotBadge.setText("🤖");
        else if ("armed".equals(state)) robotBadge.setText("🤖");
        else robotBadge.setText("🤖");
    }

    private void scheduleRestart(long delay) {
        handler.postDelayed(() -> { if (!destroyed) beginRecognition(); }, delay);
    }

    private String normalize(String value) {
        return value.toLowerCase(new Locale("vi", "VN")).trim()
            .replaceAll("[.!?,;:]", " ").replaceAll("\\s+", " ").trim();
    }

    private void processPhrase(String phrase) {
        String s = normalize(phrase);
        String wakeText = Normalizer.normalize(s, Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'd');
        int wakeAt = wakeText.indexOf("tro ly");
        if (wakeAt >= 0) {
            vibrateWake();
            setRobotState("armed");
            String command = (s.substring(0, wakeAt) + " " + s.substring(wakeAt + "trợ lý".length())).trim();
            command = command.replaceAll("\\s+", " ").trim();
            if (command.isEmpty()) {
                armed = true; armedUntil = System.currentTimeMillis() + 12000L;
                showToast("Tôi đang nghe.");
                speak("Tôi đang nghe. Bạn hãy nói lệnh.");
                return;
            }
            armed = false; executeCommand(command); return;
        }
        if (armed && System.currentTimeMillis() <= armedUntil) {
            armed = false; executeCommand(s);
        } else armed = false;
    }

    private void executeCommand(String raw) {
        String s = normalize(raw);
        if (s.isEmpty()) return;
        setRobotState("working");

        // Multi-step requests go to the planner before any single-command shortcut can consume them.
        boolean compound = s.contains(" rồi ") || s.contains(" sau đó ") || s.contains(" tiếp theo ")
            || s.contains(" và ") || s.contains(" đồng thời ")
            || (s.contains("mở ") && (s.contains("tìm") || s.contains("đọc") || s.contains("cuộn")
                || s.contains("nhấn") || s.contains("vuốt") || s.contains("nhập")));
        if (compound && LocalAiBridge.isModelInstalled(this)) {
            speak("Tôi đang chia yêu cầu thành các bước và kiểm tra từng bước.");
            LocalAiBridge.runAgent(this, s, VoiceAgentAccessibilityService.readScreenText(),
                new LocalAiBridge.AgentToolExecutor() {
                    @Override public String execute(String tool, String argumentsJson) {
                        return executeAgentTool(tool, argumentsJson);
                    }
                },
                new LocalAiBridge.Callback() {
                    @Override public void onResult(String answer) { speak(answer); }
                    @Override public void onError(String message) { speak(message); }
                });
            return;
        }

        if (s.contains("tải bộ não ai") || s.contains("cài bộ não ai") || s.contains("tải mô hình ai")) {
            downloadLocalModel(); return;
        }

        if (s.startsWith("tìm kiếm ") || s.startsWith("tra cứu web ") || s.startsWith("tìm trên mạng ")) {
            String query = s.replaceFirst("^(tìm kiếm |tra cứu web |tìm trên mạng )", "").trim();
            if (query.isEmpty()) { speak("Bạn muốn tìm nội dung gì?"); return; }
            if (!hasInternet()) { speak("Hiện không có Internet. Tôi sẽ dùng khả năng AI cục bộ nếu đã cài mô hình."); return; }
            try {
                Intent search = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query)));
                search.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(search);
                speak("Đang tìm kiếm trên web. Kết quả sẽ mở trong trình duyệt.");
            } catch (Exception e) { speak("Tôi chưa mở được trình duyệt."); }
            return;
        }

        if (s.contains("dừng nghe") || s.contains("tắt trợ lý") || s.contains("ngừng hoạt động")) {
            speak("Tôi sẽ tắt nghe.");
            handler.postDelayed(this::stopSelf, 500); return;
        }

        if (s.contains("đọc màn hình") || s.contains("đọc nội dung") || s.contains("đọc trang này") || s.contains("đọc thông tin")) {
            String visible = VoiceAgentAccessibilityService.readScreenText();
            if (visible.isEmpty()) speak("Tôi chưa đọc được nội dung. Hãy bật quyền Trợ năng và thử lại.");
            else speak(visible);
            return;
        }

        if (s.contains("quay lại") || s.equals("trở lại") || s.equals("back")) {
            reply(VoiceAgentAccessibilityService.global("back"), "Đã quay lại.", "Không thực hiện được. Hãy bật quyền Trợ năng VoiceAgent."); return;
        }
        if (s.contains("màn hình chính") || s.equals("về trang chủ") || s.equals("về nhà")) {
            reply(VoiceAgentAccessibilityService.global("home"), "Đã về màn hình chính.", "Không thực hiện được. Hãy bật quyền Trợ năng."); return;
        }
        if (s.contains("mở thông báo") || s.contains("kéo thanh thông báo")) {
            reply(VoiceAgentAccessibilityService.global("notifications"), "Đã mở bảng thông báo.", "Hãy bật quyền Trợ năng VoiceAgent."); return;
        }
        if (s.contains("cài đặt nhanh") || s.contains("bật tắt nhanh")) {
            reply(VoiceAgentAccessibilityService.global("quick_settings"), "Đã mở cài đặt nhanh.", "Hãy bật quyền Trợ năng VoiceAgent."); return;
        }

        if (s.contains("cuộn") || s.contains("lướt") || s.contains("kéo")) {
            String direction = null;
            if (s.contains("xuống") || s.contains("dưới")) direction = "down";
            else if (s.contains("lên") || s.contains("trên")) direction = "up";
            if (direction != null) {
                boolean longSwipe = s.contains("nhanh") || s.contains("nhiều") || s.contains("xa") || s.contains("mạnh");
                boolean ok = VoiceAgentAccessibilityService.scroll(direction, longSwipe);
                reply(ok, direction.equals("down") ? "Đã cuộn xuống." : "Đã cuộn lên.",
                    "Chưa cuộn được. Hãy bật quyền Trợ năng VoiceAgent."); return;
            }
        }

        if (s.contains("vuốt") || s.contains("lướt")) {
            String direction = s.contains("sang trái") || s.contains("qua trái") ? "left" :
                (s.contains("sang phải") || s.contains("qua phải") ? "right" : null);
            if (direction != null) {
                boolean ok = VoiceAgentAccessibilityService.swipe(direction);
                reply(ok, direction.equals("left") ? "Đã vuốt sang trái." : "Đã vuốt sang phải.",
                    "Chưa vuốt được. Hãy bật quyền Trợ năng VoiceAgent."); return;
            }
        }

        if (s.startsWith("nhập ") || s.startsWith("gõ ") || s.startsWith("điền ")) {
            String value = s.replaceFirst("^(nhập |gõ |điền )", "").trim();
            boolean ok = VoiceAgentAccessibilityService.setFocusedText(value);
            reply(ok, "Đã nhập nội dung.", "Không tìm thấy ô nhập đang được chọn. Hãy chạm vào ô cần nhập trước."); return;
        }

        String[] names = {"facebook", "zalo", "chrome", "messenger", "youtube"};
        String[] packages = {"com.facebook.katana", "com.zing.zalo", "com.android.chrome", "com.facebook.orca", "com.google.android.youtube"};
        for (int i = 0; i < names.length; i++) {
            if (s.equals("mở " + names[i]) || s.equals(names[i]) || s.equals("vào " + names[i])) {
                Intent launch = getPackageManager().getLaunchIntentForPackage(packages[i]);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try { startActivity(launch); speak("Đang mở " + names[i] + "."); showToast("Đang mở " + names[i]); }
                    catch (Exception e) { speak("Tôi chưa mở được ứng dụng này."); }
                } else { speak(names[i] + " chưa được cài đặt."); }
                return;
            }
        }

        String target = null;
        if (s.startsWith("nhấn vào ")) target = s.substring("nhấn vào ".length()).trim();
        else if (s.startsWith("bấm vào ")) target = s.substring("bấm vào ".length()).trim();
        else if (s.startsWith("chạm vào ")) target = s.substring("chạm vào ".length()).trim();
        if (target == null && s.startsWith("chọn ")) target = s.substring("chọn ".length()).trim();
        if (target == null && s.startsWith("chọn mục ")) target = s.substring("chọn mục ".length()).trim();
        if (target != null && !target.isEmpty()) {
            boolean ok = VoiceAgentAccessibilityService.clickText(target);
            reply(ok, "Đã nhấn vào " + target + ".", "Tôi không tìm thấy nút " + target + " trên màn hình. Hãy kiểm tra quyền Trợ năng."); return;
        }

        if (LocalAiBridge.isModelInstalled(this)) {
            speak("Tôi đang phân tích yêu cầu và kiểm tra màn hình.");
            LocalAiBridge.runAgent(this, s, VoiceAgentAccessibilityService.readScreenText(),
                new LocalAiBridge.AgentToolExecutor() {
                    @Override public String execute(String tool, String argumentsJson) {
                        return executeAgentTool(tool, argumentsJson);
                    }
                },
                new LocalAiBridge.Callback() {
                    @Override public void onResult(String answer) { speak(answer); }
                    @Override public void onError(String message) { speak(message); }
                });
        } else {
            speak("Tôi đã nghe: " + s + ". Các thao tác cơ bản vẫn hoạt động. Để trò chuyện thông minh ngoại tuyến, hãy cài bộ não AI bằng câu lệnh tải bộ não AI.");
            showToast("Chưa cài mô hình AI cục bộ.");
        }
    }


    /** Executes only the small, explicitly allow-listed tool set requested by the local planner. */
    private String executeAgentTool(String tool, String argumentsJson) {
        try {
            JSONObject args = new JSONObject(argumentsJson == null ? "{}" : argumentsJson);
            if ("open_app".equals(tool)) {
                String app = args.optString("app", "").toLowerCase(Locale.ROOT);
                String[] names = {"facebook", "zalo", "chrome", "messenger", "youtube"};
                String[] packages = {"com.facebook.katana", "com.zing.zalo", "com.android.chrome", "com.facebook.orca", "com.google.android.youtube"};
                for (int i = 0; i < names.length; i++) {
                    if (names[i].equals(app)) {
                        Intent launch = getPackageManager().getLaunchIntentForPackage(packages[i]);
                        if (launch == null) return app + " chưa được cài đặt.";
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(launch);
                        Thread.sleep(900L);
                        return "Đã gửi yêu cầu mở " + app + ". Màn hình hiện tại: " + VoiceAgentAccessibilityService.readScreenText();
                    }
                }
                return "Ứng dụng không nằm trong danh sách được cấp quyền.";
            }
            if ("read_screen".equals(tool)) {
                Thread.sleep(350L);
                String visible = VoiceAgentAccessibilityService.readScreenText();
                return visible.isEmpty() ? "Không đọc được cây trợ năng ở màn hình hiện tại." : visible;
            }
            if ("click_text".equals(tool)) {
                String label = args.optString("text", "");
                boolean ok = VoiceAgentAccessibilityService.clickText(label);
                if (ok) Thread.sleep(500L);
                return ok ? "Đã nhấn vào nhãn: " + label + ". Màn hình: " + VoiceAgentAccessibilityService.readScreenText()
                    : "Không tìm thấy hoặc không nhấn được nhãn: " + label;
            }
            if ("scroll".equals(tool)) {
                String direction = args.optString("direction", "");
                boolean ok = VoiceAgentAccessibilityService.scroll(direction, args.optBoolean("long", false));
                if (ok) Thread.sleep(450L);
                return ok ? "Đã gửi thao tác cuộn " + direction + ". Màn hình: " + VoiceAgentAccessibilityService.readScreenText()
                    : "Không cuộn được ở màn hình hiện tại.";
            }
            if ("swipe".equals(tool)) {
                String direction = args.optString("direction", "");
                boolean ok = VoiceAgentAccessibilityService.swipe(direction);
                if (ok) Thread.sleep(450L);
                return ok ? "Đã gửi thao tác vuốt " + direction + ". Màn hình: " + VoiceAgentAccessibilityService.readScreenText()
                    : "Không vuốt được ở màn hình hiện tại.";
            }
            if ("type_text".equals(tool)) {
                String value = args.optString("text", "");
                boolean ok = VoiceAgentAccessibilityService.setFocusedText(value);
                return ok ? "Đã nhập văn bản vào ô đang được chọn." : "Không có ô nhập đang được focus.";
            }
            if ("back".equals(tool)) {
                boolean ok = VoiceAgentAccessibilityService.global("back");
                if (ok) Thread.sleep(400L);
                return ok ? "Đã quay lại. Màn hình: " + VoiceAgentAccessibilityService.readScreenText() : "Không thực hiện được lệnh quay lại.";
            }
            if ("home".equals(tool)) {
                boolean ok = VoiceAgentAccessibilityService.global("home");
                if (ok) Thread.sleep(400L);
                return ok ? "Đã về màn hình chính." : "Không thực hiện được lệnh về màn hình chính.";
            }
            if ("search_web".equals(tool)) {
                String query = args.optString("query", "").trim();
                if (query.isEmpty()) return "Thiếu nội dung cần tìm.";
                if (!hasInternet()) return "Hiện không có Internet.";
                Intent search = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query)));
                search.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(search);
                Thread.sleep(1400L);
                return "Đã mở kết quả Google cho: " + query + ". Nội dung đang hiển thị: " + VoiceAgentAccessibilityService.readScreenText();
            }
            return "Công cụ không được cấp quyền.";
        } catch (Exception e) {
            return "Thao tác gặp lỗi: " + (e.getMessage() == null ? "không xác định" : e.getMessage());
        }
    }

    private boolean hasInternet() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            android.net.Network network = cm.getActiveNetwork();
            NetworkCapabilities caps = network == null ? null : cm.getNetworkCapabilities(network);
            return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        } catch (Exception e) { return false; }
    }

    private void downloadLocalModel() {
        if (LocalAiBridge.isModelInstalled(this)) {
            speak("Bộ não AI đã được cài. Bạn có thể giao yêu cầu nhiều bước.");
            return;
        }
        if (!hasInternet()) {
            speak("Cần Internet để tải mô hình AI. Sau khi tải và nhập mô hình, trợ lý có thể chạy AI cục bộ.");
            return;
        }
        try {
            Intent license = new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://huggingface.co/litert-community/Gemma3-1B-IT"));
            license.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(license);
            speak("Tôi đã mở trang mô hình Gemma. Hãy đăng nhập và chấp nhận điều khoản Gemma, sau đó tải tệp gemma3-1b-it-int4.litertlm khoảng 584 megabyte. Quay lại VoiceAgent và chọn tệp mô hình đã tải.");
            showToast("Sau khi tải mô hình, mở VoiceAgent và chọn tệp .litertlm để nhập.");
        } catch (Exception e) {
            speak("Không mở được trang tải mô hình. Hãy thử mở Hugging Face bằng trình duyệt.");
        }
    }

    private void reply(boolean ok, String yes, String no) { speak(ok ? yes : no); showToast(ok ? yes : no); }

    private void speak(String message) {
        if (tts == null || destroyed) return;
        long now = System.currentTimeMillis();
        if (now - lastSpokenAt < 350) return;
        lastSpokenAt = now;
        handler.post(() -> {
            if (tts != null && !destroyed) {
                if (Build.VERSION.SDK_INT >= 21) tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "va_" + now);
                else tts.speak(message, TextToSpeech.QUEUE_FLUSH, null);
            }
        });
    }

    private void showToast(String message) {
        handler.post(() -> Toast.makeText(getApplicationContext(), message, Toast.LENGTH_SHORT).show());
    }

    @Override public void onDestroy() {
        destroyed = true; handler.removeCallbacksAndMessages(null);
        if (recognizer != null) { recognizer.cancel(); recognizer.destroy(); recognizer = null; }
        if (tts != null) { tts.stop(); tts.shutdown(); tts = null; }
        if (glowDot != null) {
            glowDot.clearAnimation();
            if (windowManager != null) { try { windowManager.removeView(glowDot); } catch (Exception ignored) { } }
        }
        super.onDestroy();
    }
}