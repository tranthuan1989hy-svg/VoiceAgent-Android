package com.voiceagent.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.RecognitionListener;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private TextView status, transcript;
    private EditText draft;
    private TextToSpeech tts;
    private SpeechRecognizer recognizer;
    private static final int REQ_AUDIO = 21;
    private final Map<String,String> apps = new LinkedHashMap<>();

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        apps.put("facebook","com.facebook.katana");
        apps.put("zalo","com.zing.zalo");
        apps.put("chrome","com.android.chrome");
        apps.put("messenger","com.facebook.orca");
        apps.put("youtube","com.google.android.youtube");
        tts = new TextToSpeech(this, null);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(28,32,28,24);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setBackgroundColor(0xFFF7F8FA);

        TextView title = new TextView(this);
        title.setText("VOICEAGENT"); title.setTextSize(25); title.setTextColor(0xFF172033);
        page.addView(title);

        status = new TextView(this);
        status.setText("Sẵn sàng. Nhấn nút micro để ra lệnh.");
        status.setTextSize(15); status.setPadding(0,18,0,12);
        page.addView(status);

        Button mic = new Button(this); mic.setText("🎙 NÓI LỆNH");
        page.addView(mic);
        mic.setOnClickListener(v -> listen());

        transcript = new TextView(this);
        transcript.setText("Lệnh của bạn sẽ hiển thị ở đây.");
        transcript.setTextSize(16); transcript.setPadding(0,18,0,12);
        page.addView(transcript);

        TextView label = new TextView(this);
        label.setText("Nội dung cần gửi (nếu có):"); page.addView(label);
        draft = new EditText(this);
        draft.setMinLines(3); draft.setGravity(Gravity.TOP);
        draft.setHint("GPT sẽ soạn nội dung tại đây...");
        page.addView(draft, new LinearLayout.LayoutParams(-1, 0, 1));

        Button floating = new Button(this); floating.setText("BẬT TRỢ LÝ NỔI + NGHE LỆNH");
        page.addView(floating);
        floating.setOnClickListener(v -> startFloatingAssistant());

        Button access = new Button(this); access.setText("BẬT QUYỀN TRỢ NĂNG");
        page.addView(access);
        access.setOnClickListener(v -> startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        Button send = new Button(this); send.setText("XÁC NHẬN GỬI NỘI DUNG");
        page.addView(send);
        send.setOnClickListener(v -> confirmDraft());

        setContentView(page);
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO);
    }

    private void startFloatingAssistant() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO);
            status.setText("Hãy cấp quyền micro, sau đó nhấn nút trợ lý nổi lần nữa.");
            return;
        }
        if (android.os.Build.VERSION.SDK_INT >= 23 && !android.provider.Settings.canDrawOverlays(this)) {
            Intent overlay = new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:" + getPackageName()));
            startActivity(overlay);
            status.setText("Hãy cho phép VoiceAgent hiển thị trên ứng dụng khác, rồi quay lại nhấn nút.");
            return;
        }
        Intent service = new Intent(this, FloatingVoiceService.class);
        if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(service);
        else startService(service);
        status.setText("Đã bật trợ lý nổi. Nói: 'Trợ lý VoiceAgent' rồi ra lệnh.");
    }

    private void listen() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.setText("Thiết bị chưa hỗ trợ nhận diện giọng nói."); return;
        }
        if (recognizer != null) recognizer.destroy();
        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle p){ status.setText("Đang nghe..."); }
            public void onBeginningOfSpeech(){}
            public void onRmsChanged(float r){}
            public void onBufferReceived(byte[] b){}
            public void onEndOfSpeech(){ status.setText("Đang xử lý lệnh..."); }
            public void onError(int e){ status.setText("Không nghe rõ. Hãy thử lại."); }
            public void onResults(Bundle r){
                ArrayList<String> a=r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if(a!=null&&!a.isEmpty()){ transcript.setText(a.get(0)); handleCommand(a.get(0)); }
            }
            public void onPartialResults(Bundle b){}
            public void onEvent(int t, Bundle b){}
        });
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN");
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Bạn muốn tôi làm gì?");
        recognizer.startListening(i);
    }

    private void handleCommand(String raw) {
        String s=raw.toLowerCase(Locale.ROOT);
        for(String app: apps.keySet()) {
            if(s.contains("mở "+app) || s.equals(app) || s.contains("vào "+app)) {
                openApp(app); return;
            }
        }
        // Natural Vietnamese scrolling commands.
        if (s.contains("cuộn") || s.contains("lướt") || s.contains("kéo")) {
            String direction = null;
            if (s.contains("xuống") || s.contains("dưới")) direction = "down";
            if (s.contains("lên") || s.contains("trên")) direction = "up";
            if (direction != null) {
                boolean longSwipe = s.contains("nhanh") || s.contains("nhiều") || s.contains("xa") || s.contains("mạnh");
                if (!VoiceAgentAccessibilityService.isReady()) status.setText("Chưa bật Trợ năng VoiceAgent. Hãy bật quyền Trợ năng rồi thử lại.");
                else if (VoiceAgentAccessibilityService.scroll(direction, longSwipe)) status.setText(direction.equals("down") ? "Đã cuộn xuống." : "Đã cuộn lên.");
                else status.setText("Chưa cuộn được. Màn hình hiện tại có thể không hỗ trợ thao tác này.");
                return;
            }
        }
        if(s.contains("soạn") || s.contains("viết") || s.contains("trả lời")) {
            status.setText("Đã nhận yêu cầu soạn nội dung. Bản V1 chưa kết nối GPT API; bạn có thể nhập/chỉnh sửa nội dung bên dưới.");
            draft.requestFocus(); return;
        }
        status.setText("Đã nhận lệnh: "+raw+". V1 hiện hỗ trợ mở ứng dụng và xác nhận nội dung.");
    }

    private void openApp(String name) {
        String pkg=apps.get(name);
        Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);
        if(launch==null){ status.setText(name+" chưa được cài đặt."); return; }
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(launch);
        status.setText("Đã mở "+name+".");
    }

    private void confirmDraft() {
        String content=draft.getText().toString().trim();
        if(content.isEmpty()){ status.setText("Chưa có nội dung để xác nhận."); return; }
        new AlertDialog.Builder(this)
            .setTitle("Xác nhận gửi nội dung")
            .setMessage("Bạn có chắc chắn muốn gửi nội dung sau?\n\n"+content)
            .setNegativeButton("Sửa lại", (d,w)->{})
            .setPositiveButton("Tôi xác nhận", (d,w)->{
                status.setText("Đã xác nhận. V1 chỉ hiển thị xác nhận; chưa tự bấm Gửi trong ứng dụng.");
                Toast.makeText(this,"Bản V1 chưa tự gửi nội dung.",Toast.LENGTH_LONG).show();
            }).show();
    }

    @Override protected void onDestroy() {
        if(recognizer!=null) recognizer.destroy();
        if(tts!=null) tts.shutdown();
        super.onDestroy();
    }
}
