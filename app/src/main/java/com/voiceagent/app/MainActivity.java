package com.voiceagent.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.RecognitionListener;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.*;
import java.io.InputStream;
import java.io.FileOutputStream;
import java.io.File;

public class MainActivity extends Activity {
    private TextView status, transcript, listeningLabel, accessStatus;
    private EditText draft;
    private TextToSpeech tts;
    private SpeechRecognizer recognizer;
    private static final int REQ_AUDIO = 21;
    private static final int REQ_MODEL = 44;
    private final Map<String,String> apps = new LinkedHashMap<>();
    private int bg = Color.rgb(10, 16, 29);
    private int panel = Color.rgb(24, 33, 51);
    private int accent = Color.rgb(73, 220, 204);
    private boolean serviceRequested = false;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        if (Build.VERSION.SDK_INT >= 23) getWindow().getDecorView().setSystemUiVisibility(0);

        apps.put("facebook","com.facebook.katana");
        apps.put("zalo","com.zing.zalo");
        apps.put("chrome","com.android.chrome");
        apps.put("messenger","com.facebook.orca");
        apps.put("youtube","com.google.android.youtube");
        tts = new TextToSpeech(this, result -> {
            if (tts != null && result == TextToSpeech.SUCCESS) tts.setLanguage(new Locale("vi", "VN"));
        });

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(bg);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(20), dp(22), dp(28));
        scroll.addView(page);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setOrientation(LinearLayout.HORIZONTAL);
        TextView brand = text("VOICEAGENT", 13, accent, true);
        top.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView version = text("ONE UI  •  BIXBY STYLE", 10, 0xFF9AA8BD, true);
        top.addView(version);
        page.addView(top);

        TextView greeting = text("Xin chào!", 30, Color.WHITE, true);
        LinearLayout.LayoutParams greetLp = new LinearLayout.LayoutParams(-1, -2);
        greetLp.topMargin = dp(26);
        page.addView(greeting, greetLp);
        TextView subtitle = text("Tôi có thể giúp bạn điều khiển điện thoại.", 14, 0xFFB5C0D1, false);
        page.addView(subtitle);

        LinearLayout hero = card();
        hero.setGravity(Gravity.CENTER);
        hero.setPadding(dp(18), dp(22), dp(18), dp(22));
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(-1, -2);
        heroLp.topMargin = dp(24);
        page.addView(hero, heroLp);

        TextView orb = text("✦", 42, Color.WHITE, true);
        orb.setGravity(Gravity.CENTER);
        orb.setBackground(circle(accent, 0xFF9FFFF2, dp(3)));
        LinearLayout.LayoutParams orbLp = new LinearLayout.LayoutParams(dp(104), dp(104));
        hero.addView(orb, orbLp);
        orb.setElevation(dp(10));
        orb.setOnClickListener(v -> startFloatingAssistant());

        listeningLabel = text("CHẠM ĐỂ BẬT TRỢ LÝ", 12, accent, true);
        listeningLabel.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams listenLp = new LinearLayout.LayoutParams(-1, -2);
        listenLp.topMargin = dp(18);
        hero.addView(listeningLabel, listenLp);
        TextView hint = text("Nói “Trợ lý” rồi đọc câu lệnh của bạn", 13, 0xFFB5C0D1, false);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(-1, -2);
        hintLp.topMargin = dp(7);
        hero.addView(hint, hintLp);

        LinearLayout stateCard = card();
        stateCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams stateLp = new LinearLayout.LayoutParams(-1, -2);
        stateLp.topMargin = dp(16);
        page.addView(stateCard, stateLp);
        TextView stateTitle = text("TRẠNG THÁI TRỢ LÝ", 11, 0xFF9AA8BD, true);
        stateCard.addView(stateTitle);
        status = text("Chưa bật nghe nền", 15, Color.WHITE, true);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(-1, -2);
        statusLp.topMargin = dp(7);
        stateCard.addView(status, statusLp);

        TextView quickTitle = text("THAO TÁC NHANH", 12, 0xFF9AA8BD, true);
        LinearLayout.LayoutParams qTitleLp = new LinearLayout.LayoutParams(-1, -2);
        qTitleLp.topMargin = dp(24);
        page.addView(quickTitle, qTitleLp);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
        rowLp.topMargin = dp(10);
        page.addView(row1, rowLp);
        addQuick(row1, "Facebook", "facebook");
        addQuick(row1, "Zalo", "zalo");
        addQuick(row1, "YouTube", "youtube");

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams row2Lp = new LinearLayout.LayoutParams(-1, -2);
        row2Lp.topMargin = dp(9);
        page.addView(row2, row2Lp);
        addQuick(row2, "Chrome", "chrome");
        addQuick(row2, "Messenger", "messenger");
        addQuick(row2, "Nói lệnh", "voice");

        LinearLayout commandCard = card();
        commandCard.setPadding(dp(16), dp(15), dp(16), dp(15));
        LinearLayout.LayoutParams commandLp = new LinearLayout.LayoutParams(-1, -2);
        commandLp.topMargin = dp(22);
        page.addView(commandCard, commandLp);
        TextView commandTitle = text("LỆNH GẦN ĐÂY", 11, 0xFF9AA8BD, true);
        commandCard.addView(commandTitle);
        transcript = text("Chưa có lệnh nào.", 14, Color.WHITE, false);
        LinearLayout.LayoutParams transcriptLp = new LinearLayout.LayoutParams(-1, -2);
        transcriptLp.topMargin = dp(9);
        commandCard.addView(transcript, transcriptLp);

        TextView accessTitle = text("QUYỀN ĐIỀU KHIỂN", 12, 0xFF9AA8BD, true);
        LinearLayout.LayoutParams accessTitleLp = new LinearLayout.LayoutParams(-1, -2);
        accessTitleLp.topMargin = dp(24);
        page.addView(accessTitle, accessTitleLp);
        Button access = button("Thiết lập quyền Trợ năng");
        LinearLayout.LayoutParams accessLp = new LinearLayout.LayoutParams(-1, -2);
        accessLp.topMargin = dp(10);
        page.addView(access, accessLp);
        access.setOnClickListener(v -> startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        accessStatus = text("Đang kiểm tra quyền điều khiển…", 13, 0xFFFFC46B, false);
        LinearLayout.LayoutParams accessStatusLp = new LinearLayout.LayoutParams(-1, -2);
        accessStatusLp.topMargin = dp(8);
        page.addView(accessStatus, accessStatusLp);

        Button downloadModel = button("Cài bộ não AI miễn phí (tải một lần)");
        LinearLayout.LayoutParams downloadLp = new LinearLayout.LayoutParams(-1, -2);
        downloadLp.topMargin = dp(16);
        page.addView(downloadModel, downloadLp);
        downloadModel.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("Cài bộ não AI ngoại tuyến")
            .setMessage("Mô hình Gemma 3 1B khoảng 584 MB. Bạn chỉ cần tải một lần, sau đó AI chạy ngay trên điện thoại và không tính phí API. Hugging Face yêu cầu bạn đăng nhập và tự chấp nhận giấy phép Gemma trước khi tải. Sau khi tải xong, quay lại đây và chọn tệp .litertlm.")
            .setNegativeButton("Để sau", null)
            .setPositiveButton("Mở trang tải", (dialog, which) -> {
                Intent pageModel = new Intent(Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://huggingface.co/litert-community/Gemma3-1B-IT"));
                startActivity(pageModel);
            }).show());

        Button importModel = button("Chọn tệp mô hình AI đã tải (.litertlm)");
        LinearLayout.LayoutParams modelLp = new LinearLayout.LayoutParams(-1, -2);
        modelLp.topMargin = dp(9);
        page.addView(importModel, modelLp);
        importModel.setOnClickListener(v -> {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType("*/*");
            startActivityForResult(pick, REQ_MODEL);
        });

        TextView draftTitle = text("SOẠN NỘI DUNG", 12, 0xFF9AA8BD, true);
        LinearLayout.LayoutParams draftTitleLp = new LinearLayout.LayoutParams(-1, -2);
        draftTitleLp.topMargin = dp(22);
        page.addView(draftTitle, draftTitleLp);
        draft = new EditText(this);
        draft.setTextColor(Color.WHITE);
        draft.setHintTextColor(0xFF8997AA);
        draft.setHint("Nhập nội dung cần xem lại...");
        draft.setMinLines(2);
        draft.setPadding(dp(14), dp(12), dp(14), dp(12));
        draft.setBackground(round(panel, 0xFF3A4962, dp(14)));
        page.addView(draft, new LinearLayout.LayoutParams(-1, -2));
        Button confirm = button("Xác nhận nội dung");
        LinearLayout.LayoutParams confirmLp = new LinearLayout.LayoutParams(-1, -2);
        confirmLp.topMargin = dp(9);
        page.addView(confirm, confirmLp);
        confirm.setOnClickListener(v -> confirmDraft());

        TextView footer = text("VoiceAgent • Trợ lý điều khiển bằng giọng nói", 11, 0xFF738198, false);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerLp = new LinearLayout.LayoutParams(-1, -2);
        footerLp.topMargin = dp(24);
        page.addView(footer, footerLp);
        setContentView(scroll);

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO);
    }

    @Override protected void onResume() {
        super.onResume();
        if (accessStatus != null) {
            boolean ready = VoiceAgentAccessibilityService.isReady();
            accessStatus.setText(ready
                ? "✓ Quyền Trợ năng đã kết nối — có thể chạm, vuốt, cuộn và đọc màn hình."
                : "⚠ Chưa kết nối quyền Trợ năng. Bật VoiceAgent trong Cài đặt > Trợ năng > Ứng dụng đã cài đặt.");
            accessStatus.setTextColor(ready ? 0xFF58F5DF : 0xFFFFC46B);
        }
        if (status != null && LocalAiBridge.isModelInstalled(this))
            status.setText("Bộ não AI cục bộ đã được cài.");
    }

    private void addQuick(LinearLayout row, String label, String action) {
        Button b = button(label);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1);
        lp.setMargins(dp(3), 0, dp(3), 0);
        row.addView(b, lp);
        b.setTextSize(12);
        b.setOnClickListener(v -> {
            if ("voice".equals(action)) listen();
            else openApp(action);
        });
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(panel, 0xFF2D3A51, dp(20)));
        return c;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private Button button(String value) {
        Button b = new Button(this);
        b.setText(value); b.setTextColor(Color.WHITE); b.setTextSize(14);
        b.setAllCaps(false);
        b.setBackground(round(0xFF26364D, 0xFF43536B, dp(15)));
        return b;
    }

    private GradientDrawable round(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(radius); d.setStroke(dp(1), stroke);
        return d;
    }

    private GradientDrawable circle(int color, int stroke, int width) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL); d.setColor(color); d.setStroke(width, stroke);
        return d;
    }

    private int dp(float value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void startFloatingAssistant() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO);
            status.setText("Hãy cấp quyền micro rồi chạm bật trợ lý lần nữa.");
            return;
        }
        if (Build.VERSION.SDK_INT >= 23 && !android.provider.Settings.canDrawOverlays(this)) {
            Intent overlay = new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:" + getPackageName()));
            startActivity(overlay);
            status.setText("Cho phép VoiceAgent hiển thị trên ứng dụng khác, sau đó quay lại bật trợ lý.");
            return;
        }
        Intent service = new Intent(this, FloatingVoiceService.class);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(service); else startService(service);
        serviceRequested = true;
        status.setText("Đang khởi động trợ lý nghe nền…");
        listeningLabel.setText("TRỢ LÝ ĐANG ĐƯỢC KHỞI ĐỘNG");
        Toast.makeText(this, "VoiceAgent đã khởi động. Bạn có thể quay về ứng dụng khác; biểu tượng nổi luôn ở trên màn hình.", Toast.LENGTH_LONG).show();
        new android.os.Handler(getMainLooper()).postDelayed(this::finish, 900);
    }

    private void listen() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.setText("Thiết bị chưa hỗ trợ nhận diện giọng nói."); return;
        }
        if (recognizer != null) { recognizer.destroy(); recognizer = null; }
        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle p){ status.setText("Đang nghe lệnh…"); }
            public void onBeginningOfSpeech(){}
            public void onRmsChanged(float r){}
            public void onBufferReceived(byte[] b){}
            public void onEndOfSpeech(){ status.setText("Đang xử lý…"); }
            public void onError(int e){ status.setText("Không nhận diện được. Hãy thử lại."); }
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
        if (s.contains("đọc màn hình") || s.contains("đọc nội dung") || s.contains("đọc trang này") || s.contains("đọc thông tin")) {
            String visible = VoiceAgentAccessibilityService.readScreenText();
            if (visible.isEmpty()) status.setText("Không đọc được. Hãy bật quyền Trợ năng VoiceAgent.");
            else {
                status.setText("Đang đọc nội dung màn hình.");
                if (tts != null) tts.speak(visible, TextToSpeech.QUEUE_FLUSH, null);
            }
            return;
        }
        if (s.contains("quay lại") || s.equals("trở lại") || s.equals("back")) {
            status.setText(VoiceAgentAccessibilityService.global("back") ? "Đã quay lại." : "Hãy bật quyền Trợ năng VoiceAgent.");
            return;
        }
        if (s.contains("màn hình chính") || s.equals("về trang chủ") || s.equals("về nhà")) {
            status.setText(VoiceAgentAccessibilityService.global("home") ? "Đã về màn hình chính." : "Hãy bật quyền Trợ năng VoiceAgent.");
            return;
        }
        if (s.startsWith("nhấn vào ") || s.startsWith("bấm vào ") || s.startsWith("chạm vào ")) {
            String target = s.replaceFirst("^(nhấn vào |bấm vào |chạm vào )", "").trim();
            boolean ok = VoiceAgentAccessibilityService.clickText(target);
            status.setText(ok ? "Đã nhấn vào " + target : "Không tìm thấy " + target + " hoặc chưa bật Trợ năng.");
            return;
        }
        for(String app: apps.keySet()) {
            if(s.contains("mở "+app) || s.equals(app) || s.contains("vào "+app)) { openApp(app); return; }
        }
        if (s.contains("cuộn") || s.contains("lướt") || s.contains("kéo")) {
            String direction = (s.contains("xuống") || s.contains("dưới")) ? "down" :
                ((s.contains("lên") || s.contains("trên")) ? "up" : null);
            if (direction != null) {
                boolean longSwipe = s.contains("nhanh") || s.contains("nhiều") || s.contains("xa") || s.contains("mạnh");
                if (!VoiceAgentAccessibilityService.isReady()) status.setText("Cần bật quyền Trợ năng VoiceAgent.");
                else status.setText(VoiceAgentAccessibilityService.scroll(direction, longSwipe) ? "Đã gửi thao tác cuộn." : "Không cuộn được ở màn hình này.");
                return;
            }
        }
        status.setText("Đã nhận lệnh: " + raw);
    }

    private void openApp(String name) {
        String pkg=apps.get(name);
        if (pkg == null) return;
        Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);
        if(launch==null){ status.setText(name+" chưa được cài đặt."); return; }
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { startActivity(launch); status.setText("Đang mở "+name+"."); }
        catch(Exception e) { status.setText("Không thể mở "+name+" lúc này."); }
    }

    private void confirmDraft() {
        String content=draft.getText().toString().trim();
        if(content.isEmpty()){ status.setText("Chưa có nội dung để xác nhận."); return; }
        new AlertDialog.Builder(this)
            .setTitle("Xác nhận nội dung")
            .setMessage("Bạn có chắc chắn muốn tiếp tục với nội dung này?\n\n"+content)
            .setNegativeButton("Sửa lại", (d,w)->{})
            .setPositiveButton("Tôi xác nhận", (d,w)->{
                status.setText("Đã xác nhận nội dung. Bản hiện tại chưa tự gửi trong ứng dụng khác.");
                Toast.makeText(this,"Chưa có chức năng tự gửi.",Toast.LENGTH_LONG).show();
            }).show();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_MODEL || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        try {
            File target = LocalAiBridge.modelFile(this);
            File parent = target.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            try (InputStream in = getContentResolver().openInputStream(data.getData());
                 FileOutputStream out = new FileOutputStream(target)) {
                if (in == null) throw new IllegalStateException("Không mở được tệp đã chọn.");
                byte[] buffer = new byte[1024 * 1024];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                out.flush();
            }
            if (target.length() < 500_000_000L) {
                target.delete();
                status.setText("Tệp quá nhỏ hoặc không đúng mô hình Gemma 3 1B.");
                return;
            }
            status.setText("Đã nhập mô hình AI vào điện thoại. Khởi động lại VoiceAgent để sử dụng.");
            Toast.makeText(this, "Đã cài mô hình AI cục bộ.", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            status.setText("Không nhập được mô hình: " + (e.getMessage() == null ? "lỗi tệp" : e.getMessage()));
        }
    }

    @Override protected void onDestroy() {
        if(recognizer!=null) { recognizer.destroy(); recognizer=null; }
        if(tts!=null) { tts.shutdown(); tts=null; }
        super.onDestroy();
    }
}