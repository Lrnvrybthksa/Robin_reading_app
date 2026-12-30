package app.rapido.reader;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

/** The floating button. It looks at the screen only at the moment you tap it. */
public final class ButtonService extends AccessibilityService implements SharedPreferences.OnSharedPreferenceChangeListener {
  static boolean on;
  private WindowManager wm; private Bubble bubble; private WindowManager.LayoutParams bp; private ReaderView reader; private boolean busy; private final Handler main = new Handler(Looper.getMainLooper()); private Look k;

  @Override protected void onServiceConnected() { on = true; wm = (WindowManager) getSystemService(WINDOW_SERVICE); k = new Look(this); Prefs.of(this).registerOnSharedPreferenceChangeListener(this); refresh(); }
  @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
  @Override public void onInterrupt() {}
  @Override public boolean onUnbind(Intent i) { end(); return super.onUnbind(i); }
  @Override public void onDestroy() { end(); super.onDestroy(); }
  private void end() { on = false; if (wm == null) return; Prefs.of(this).unregisterOnSharedPreferenceChangeListener(this); closeReader(); drop(); wm = null; }
  @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) { if ("shown".equals(key)) refresh(); }
  @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); if (wm == null) return; k = new Look(this); if (bubble != null) { clamp(); wm.updateViewLayout(bubble, bp); } }

  private void refresh() { if (wm == null) return; if (Prefs.shown(this) && reader == null) { if (bubble == null) { int z = k.dp(54); bp = new WindowManager.LayoutParams(z, z, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT); bp.gravity = Gravity.TOP | Gravity.LEFT; bp.setTitle("Robin button"); Point s = screen(); bp.x = Prefs.of(this).getInt("bx", s.x); bp.y = Prefs.of(this).getInt("by", s.y / 2); clamp(); bubble = new Bubble(this); wm.addView(bubble, bp); } } else drop(); }
  private void drop() { if (bubble != null) { wm.removeView(bubble); bubble = null; } }
  private Point screen() { Point p = new Point(); wm.getDefaultDisplay().getSize(p); return p; }
  private void clamp() { Point s = screen(); bp.x = bp.x + bp.width / 2 < s.x / 2 ? k.dp(4) : s.x - bp.width - k.dp(4); bp.y = Math.max(k.dp(24), Math.min(s.y - bp.height - k.dp(48), bp.y)); }

  private void grab() {
    if (busy || reader != null) return; busy = true; if (bubble != null) bubble.invalidate(); final AccessibilityNodeInfo front = target();
    new Thread(new Runnable() { @Override public void run() { List<String> found = new ArrayList<>(); AccessibilityNodeInfo root = front;
      /* a browser prepares its text only once something asks for it, so an empty first look gets two more tries */
      for (int go = 0; go < 3 && found.isEmpty(); go++) { if (go > 0) { SystemClock.sleep(700); if (root != null) root.refresh(); } try { if (root != null) { Finder f = new Finder(); f.walk(root, false, 0, 0); found = Core.paragraphs(f.out); } } catch (RuntimeException e) { /* the screen changed while it was being read */ } }
      final List<String> t = found;
      main.post(new Runnable() { @Override public void run() { busy = false; if (bubble != null) bubble.invalidate(); if (wm == null) return; if (t.isEmpty()) Toast.makeText(ButtonService.this, "No readable text here. It may be a picture, or this app may block it.", Toast.LENGTH_LONG).show(); else openReader(t); } }); } }, "rapido-grab").start();
  }
  /** The app window in front, not Robin's own button. */
  private AccessibilityNodeInfo target() { AccessibilityNodeInfo best = null; for (AccessibilityWindowInfo w : getWindows()) { if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue; AccessibilityNodeInfo r = w.getRoot(); if (r == null) continue; if (w.isFocused() || w.isActive()) return r; if (best == null) best = r; } return best != null ? best : getRootInActiveWindow(); }
  private void openReader(List<String> t) { drop(); reader = new ReaderView(this, t, new Runnable() { @Override public void run() { closeReader(); refresh(); } }); WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, 0, PixelFormat.OPAQUE); p.setTitle("Robin reader"); wm.addView(reader, p); reader.requestFocus(); }
  private void closeReader() { if (reader != null) { ReaderView r = reader; reader = null; wm.removeView(r); } }

  /** Walks the screen's text in reading order. Skips passwords, typing boxes and buttons. */
  private static final class Finder {
    final List<Core.Piece> out = new ArrayList<>(); private int seen, ids; private final long stop = SystemClock.uptimeMillis() + 3000; private final Rect r = new Rect();
    void walk(AccessibilityNodeInfo n, boolean web, int block, int depth) {
      if (n == null || depth > 60 || ++seen > 6000 || SystemClock.uptimeMillis() > stop) return; String cls = String.valueOf(n.getClassName()); if (n.isPassword() || n.isEditable() || cls.endsWith("Button") || cls.endsWith("EditText") || cls.endsWith("Switch") || cls.endsWith("CheckBox")) return; web |= cls.endsWith("WebView");
      if (!web && !n.isVisibleToUser()) return; CharSequence t = n.getText(); int kids = n.getChildCount(); boolean has = t != null && t.toString().trim().length() > 0;
      if (has && (!web || kids == 0)) { add(n, t, web, block); return; }
      int before = out.size(), id = web && n.isClickable() ? block : ++ids; for (int i = 0; i < kids; i++) walk(n.getChild(i), web, id, depth + 1);
      if (out.size() == before && !cls.endsWith("WebView")) { if (!has && web && !cls.contains("Image")) t = n.getContentDescription(); if (t != null) add(n, t, web, block); }
    }
    private void add(AccessibilityNodeInfo n, CharSequence t, boolean web, int block) { n.getBoundsInScreen(r); out.add(new Core.Piece(t.toString(), block, r.top, r.bottom, web, n.isVisibleToUser())); }
  }

  private final class Bubble extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private float sx, sy; private int ox, oy; private boolean moved, held; private final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
    private final Runnable hold = new Runnable() { @Override public void run() { held = true; startActivity(new Intent(ButtonService.this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } };
    Bubble(Context c) { super(c); setContentDescription("Read this screen in Robin"); setAlpha(.9f); }
    @Override protected void onDraw(Canvas c) { float w = getWidth(), u = w / 54; p.setColor(0xff07262b); c.drawCircle(w / 2, w / 2, w / 2 - u, p); p.setColor(busy ? 0xff8ff0ec : 0xff52e0dc); c.drawCircle(w / 2, w / 2, w / 2 - 3 * u, p); p.setColor(0xffffffff); c.drawRoundRect(13 * u, 22 * u, 32 * u, 32 * u, 3 * u, 3 * u, p); p.setColor(0xff07262b); float[][] b = {{16, 16, 36}, {16, 25.2f, 40}, {16, 35, 32}}; for (float[] x : b) c.drawRoundRect(x[0] * u, x[1] * u, x[2] * u, (x[1] + 3.6f) * u, 1.8f * u, 1.8f * u, p); }
    @Override public boolean performClick() { super.performClick(); grab(); return true; }
    @Override public boolean onTouchEvent(MotionEvent e) { switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN: sx = e.getRawX(); sy = e.getRawY(); ox = bp.x; oy = bp.y; moved = held = false; postDelayed(hold, 600); return true;
        case MotionEvent.ACTION_MOVE: if (!moved && Math.hypot(e.getRawX() - sx, e.getRawY() - sy) > slop) { moved = true; removeCallbacks(hold); } if (moved && !held && bubble != null) { bp.x = ox + (int) (e.getRawX() - sx); bp.y = oy + (int) (e.getRawY() - sy); wm.updateViewLayout(this, bp); } return true;
        case MotionEvent.ACTION_UP: removeCallbacks(hold); if (held) return true; if (!moved) performClick(); else if (bubble != null) { clamp(); wm.updateViewLayout(this, bp); Prefs.of(getContext()).edit().putInt("bx", bp.x).putInt("by", bp.y).apply(); } return true;
        case MotionEvent.ACTION_CANCEL: removeCallbacks(hold); return true; default: return super.onTouchEvent(e); } }
    @Override protected void onDetachedFromWindow() { removeCallbacks(hold); super.onDetachedFromWindow(); }
  }
}
