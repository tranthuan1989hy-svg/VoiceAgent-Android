package com.voiceagent.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.List;
import java.util.Locale;

/** Accessibility bridge for explicit user-requested navigation and screen actions. */
public class VoiceAgentAccessibilityService extends AccessibilityService {
    private static volatile VoiceAgentAccessibilityService instance;

    @Override public void onServiceConnected() { super.onServiceConnected(); instance = this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { }
    @Override public void onDestroy() { if (instance == this) instance = null; super.onDestroy(); }
    public static boolean isReady() { return instance != null; }

    public static boolean global(String action) {
        VoiceAgentAccessibilityService s = instance;
        if (s == null) return false;
        if ("back".equals(action)) return s.performGlobalAction(GLOBAL_ACTION_BACK);
        if ("home".equals(action)) return s.performGlobalAction(GLOBAL_ACTION_HOME);
        if ("notifications".equals(action)) return s.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
        if ("quick_settings".equals(action)) return s.performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS);
        return false;
    }

    /** Click a visible, exact-ish label chosen by the user. */
    public static boolean clickText(String label) {
        VoiceAgentAccessibilityService s = instance;
        if (s == null || label == null || label.trim().isEmpty()) return false;
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) return false;
        try {
            List<AccessibilityNodeInfo> matches = root.findAccessibilityNodeInfosByText(label.trim());
            if (matches == null) return false;
            for (AccessibilityNodeInfo node : matches) {
                AccessibilityNodeInfo current = node;
                while (current != null) {
                    if (current.isClickable() && current.isEnabled()) {
                        boolean ok = current.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                        if (ok) return true;
                    }
                    AccessibilityNodeInfo parent = current.getParent();
                    if (current != node) current.recycle();
                    current = parent;
                }
            }
            return false;
        } finally {
            root.recycle();
        }
    }

    /** Read visible text and content descriptions from the active screen. */
    public static String readScreenText() {
        VoiceAgentAccessibilityService s = instance;
        if (s == null) return "";
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) return "";
        StringBuilder out = new StringBuilder();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        try {
            collectVisibleText(root, out, seen);
        } finally {
            root.recycle();
        }
        String result = out.toString().trim();
        if (result.length() > 3500) result = result.substring(0, 3500);
        return result;
    }

    private static void collectVisibleText(AccessibilityNodeInfo node, StringBuilder out, java.util.Set<String> seen) {
        if (node == null || out.length() >= 3500) return;
        CharSequence text = node.getText();
        CharSequence description = node.getContentDescription();
        appendUnique(out, seen, text);
        appendUnique(out, seen, description);
        for (int i = 0; i < node.getChildCount() && out.length() < 3500; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                collectVisibleText(child, out, seen);
                child.recycle();
            }
        }
    }

    private static void appendUnique(StringBuilder out, java.util.Set<String> seen, CharSequence value) {
        if (value == null) return;
        String item = value.toString().trim();
        if (item.isEmpty() || !seen.add(item)) return;
        if (out.length() > 0) out.append(". ");
        out.append(item);
    }

    /** Set text in the currently focused editable field. The user must focus the field first. */
    public static boolean setFocusedText(String value) {
        VoiceAgentAccessibilityService s = instance;
        if (s == null || value == null) return false;
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) return false;
        try {
            AccessibilityNodeInfo focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
            if (focused == null) return false;
            try {
                if (!focused.isEditable() || !focused.isEnabled()) return false;
                android.os.Bundle args = new android.os.Bundle();
                args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value);
                return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
            } finally { focused.recycle(); }
        } finally { root.recycle(); }
    }

    /** Swipe horizontally in the active app. */
    public static boolean swipe(String direction) {
        VoiceAgentAccessibilityService service = instance;
        if (service == null || Build.VERSION.SDK_INT < 24) return false;
        DisplayMetrics dm = service.getResources().getDisplayMetrics();
        float y = dm.heightPixels * 0.50f;
        float startX = "left".equals(direction) ? dm.widthPixels * 0.82f : dm.widthPixels * 0.18f;
        float endX = "left".equals(direction) ? dm.widthPixels * 0.18f : dm.widthPixels * 0.82f;
        Path path = new Path(); path.moveTo(startX, y); path.lineTo(endX, y);
        GestureDescription gesture = new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(path, 0, 350L)).build();
        return service.dispatchGesture(gesture, null, null);
    }

    // down reveals lower content; up reveals higher content.
    public static boolean scroll(String direction, boolean longSwipe) {
        VoiceAgentAccessibilityService service = instance;
        if (service == null || Build.VERSION.SDK_INT < 24) return false;
        boolean forward = "down".equals(direction);
        AccessibilityNodeInfo root = service.getRootInActiveWindow();
        if (root != null) {
            boolean handled = tryScrollNode(root, forward);
            root.recycle();
            if (handled) return true;
        }
        DisplayMetrics dm = service.getResources().getDisplayMetrics();
        float x = dm.widthPixels * 0.50f;
        float startY = forward ? dm.heightPixels * 0.78f : dm.heightPixels * 0.28f;
        float endY = forward ? dm.heightPixels * (longSwipe ? 0.18f : 0.42f) : dm.heightPixels * (longSwipe ? 0.82f : 0.58f);
        Path path = new Path(); path.moveTo(x, startY); path.lineTo(x, endY);
        GestureDescription gesture = new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path, 0, longSwipe ? 520L : 300L)).build();
        return service.dispatchGesture(gesture, null, null);
    }

    private static boolean tryScrollNode(AccessibilityNodeInfo node, boolean forward) {
        if (node == null) return false;
        if (node.isScrollable()) {
            int action = forward ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
            if (node.performAction(action)) return true;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                boolean done = tryScrollNode(child, forward);
                child.recycle();
                if (done) return true;
            }
        }
        return false;
    }
}