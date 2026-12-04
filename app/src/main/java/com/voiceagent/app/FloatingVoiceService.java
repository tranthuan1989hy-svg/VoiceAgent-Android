package com.voiceagent.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Locale;

public class FloatingVoiceService extends Service {
    private static final String CHANNEL = "voiceagent_listening";
    private static final int NOTIFICATION_ID = 7301;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private WindowManager windowManager;
    private View glowDot;
    private boolean listening = false;
    private boolean armed = false;
    private long armedUntil = 0L;
    private boolean destroyed = false;

    @Override public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        startForeground(NOTIFICATION_ID, buildNotification());
        showGlowIndicator();
        beginRecognition();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP_VOICE_AGENT".equals(intent.getAction())) stopSelf();
        return START_STICKY;
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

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
            .setContentText("Nói 'Trợ lý' để gọi lệnh. Chạm đốm sáng để mở cài đặt.")
            .setOngoing(true).addAction(android.R.drawable.ic_media_pause, "Tắt nghe", pending).build();
    }

    // A small glowing dot replaces the large text bubble. Tap it to open the full app.
    private void showGlowIndicator() {
        if (Build.VERSION.SDK_INT >= 23 && !android.provider.Settings.canDrawOverlays(this)) return;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        View dot = new View(this);
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(0xFF35E7D0);
        shape.setStroke(dp(2), 0xFFFFFFFF);
        dot.setBackground(shape);
        dot.setElevation(dp(9));
        dot.setContentDescription("VoiceAgent đang nghe. Chạm để mở cài đặt.");
        dot.setOnClickListener(v -> {
            Intent open = new Intent(this, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(open);
        });
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
            dp(18), dp(18),
            Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.END;
        p.x = dp(12);
        p.y = dp(12);
        try {
            windowManager.addView(dot, p);
            glowDot = dot;
            AlphaAnimation pulse = new AlphaAnimation(0.55f, 1.0f);
            pulse.setDuration(850);
            pulse.setRepeatMode(Animation.REVERSE);
            pulse.setRepeatCount(Animation.INFINITE);
            dot.startAnimation(pulse);
        } catch (Exception ignored) { }
    }

    private void beginRecognition() {
        if (destroyed || listening) return;
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            showToast("Thiết bị chưa hỗ trợ nhận diện giọng nói.");
            return;
        }
        try {
            if (recognizer != null) { recognizer.destroy(); recognizer = null; }
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(android.os.Bundle p) { listening = true; }
                @Override public void onBeginningOfSpeech() { }
                @Override public void onRmsChanged(float v) { }
                @Override public void onBufferReceived(byte[] b) { }
                @Override public void onEndOfSpeech() { listening = false; }
                @Override public void onError(int e) { listening = false; scheduleRestart(1200); }
                @Override public void onResults(android.os.Bundle r) {
                    listening = false;
                    ArrayList<String> a = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (a != null && !a.isEmpty()) processPhrase(a.get(0));
                    scheduleRestart(500);
                }
                @Override public void onPartialResults(android.os.Bundle b) { }
                @Override public void onEvent(int t, android.os.Bundle b) { }
            });
            Intent request = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            request.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN");
            request.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            request.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
            recognizer.startListening(request);
        } catch (Exception e) {
            listening = false;
            scheduleRestart(1600);
        }
    }

    private void scheduleRestart(long delay) {
        handler.postDelayed(() -> { if (!destroyed) beginRecognition(); }, delay);
    }

    private void processPhrase(String phrase) {
        String s = phrase.toLowerCase(Locale.ROOT).trim()
            .replaceAll("[.!?,;:]", " ").replaceAll("\\s+", " ").trim();

        // Wake phrase is now simply "trợ lý".
        int wakeAt = s.indexOf("trợ lý");
        if (wakeAt >= 0) {
            String command = (s.substring(0, wakeAt) + " " + s.substring(wakeAt + "trợ lý".length())).trim();
            command = command.replaceAll("\\s+", " ").trim();
            if (command.isEmpty()) {
                armed = true;
                armedUntil = System.currentTimeMillis() + 15000L;
                showToast("Tôi đang nghe. Hãy nói lệnh.");
                return;
            }
            armed = false;
            executeCommand(command);
            return;
        }

        if (armed && System.currentTimeMillis() <= armedUntil) {
            armed = false;
            executeCommand(s);
        } else {
            armed = false;
        }
    }

    private void executeCommand(String s) {
        s = s.toLowerCase(Locale.ROOT).trim();
        if (s.contains("dừng nghe") || s.contains("tắt trợ lý")) { stopSelf(); return; }

        if (s.contains("cuộn") || s.contains("lướt") || s.contains("kéo")) {
            String direction = null;
            if (s.contains("xuống") || s.contains("dưới")) direction = "down";
            if (s.contains("lên") || s.contains("trên")) direction = "up";
            if (direction != null) {
                boolean longSwipe = s.contains("nhanh") || s.contains("nhiều") || s.contains("xa");
                boolean ok = VoiceAgentAccessibilityService.scroll(direction, longSwipe);
                showToast(ok ? (direction.equals("down") ? "Đã cuộn xuống." : "Đã cuộn lên.")
                    : "Chưa cuộn được. Hãy bật Trợ năng VoiceAgent.");
                return;
            }
        }

        String[] names = {"facebook", "zalo", "chrome", "messenger", "youtube"};
        String[] packages = {"com.facebook.katana", "com.zing.zalo", "com.android.chrome", "com.facebook.orca", "com.google.android.youtube"};
        for (int i = 0; i < names.length; i++) {
            if (s.contains("mở " + names[i]) || s.equals(names[i]) || s.contains("vào " + names[i])) {
                Intent launch = getPackageManager().getLaunchIntentForPackage(packages[i]);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try { startActivity(launch); showToast("Đang mở " + names[i]); }
                    catch (Exception e) { showToast("Android chưa cho phép mở ứng dụng lúc này."); }
                } else showToast(names[i] + " chưa được cài đặt.");
                return;
            }
        }
        showToast("Tôi nghe được: " + s + ". Lệnh này chưa được hỗ trợ.");
    }

    private void showToast(String message) {
        handler.post(() -> Toast.makeText(getApplicationContext(), message, Toast.LENGTH_SHORT).show());
    }

    @Override public void onDestroy() {
        destroyed = true;
        handler.removeCallbacksAndMessages(null);
        if (recognizer != null) { recognizer.cancel(); recognizer.destroy(); recognizer = null; }
        if (glowDot != null) {
            glowDot.clearAnimation();
            if (windowManager != null) { try { windowManager.removeView(glowDot); } catch (Exception ignored) { } }
        }
        super.onDestroy();
    }
}
