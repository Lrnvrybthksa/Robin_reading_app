package app.rapido.reader;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

/** The reader itself. The floating button and the share menu both show this. */
final class ReaderView extends LinearLayout {
  private final Look k; private final Runnable onClose; private final Handler h = new Handler(Looper.getMainLooper());
  private final List<Core.Section> secs; private int sec, at; private boolean run, word, bionic; private int wpm, size;
  private final ScrollView scroll; private final Pane pane; private final Stage stage; private final TextView info, go, pace, bGuide, bWord, bBio;
  private final Runnable next = new Runnable() { @Override public void run() { step(); } };

  ReaderView(Context c, List<String> paras, Runnable close) {
    super(c); k = new Look(c); onClose = close; secs = Core.sections(paras); wpm = Prefs.wpm(c); word = Prefs.word(c); bionic = Prefs.bionic(c); size = Prefs.size(c);
    setOrientation(VERTICAL); setBackgroundColor(k.bg); setClickable(true); setFocusableInTouchMode(true);
    LinearLayout top = row(); top.setPadding(k.dp(16), k.dp(6), k.dp(8), k.dp(6));
    info = k.text("", 14, k.soft, false); top.addView(info, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
    add(top, k.button("A−", new OnClickListener() { @Override public void onClick(View v) { resize(-2); } }), 0).setContentDescription("Smaller text");
    add(top, k.button("A+", new OnClickListener() { @Override public void onClick(View v) { resize(2); } }), 0).setContentDescription("Larger text");
    add(top, k.button("Close", new OnClickListener() { @Override public void onClick(View v) { shut(); } }), 0); addView(top);
    FrameLayout mid = new FrameLayout(c); scroll = new ScrollView(c); scroll.setFillViewport(true); pane = new Pane(c); scroll.addView(pane, new ScrollView.LayoutParams(-1, -2)); stage = new Stage(c); mid.addView(scroll, new FrameLayout.LayoutParams(-1, -1)); mid.addView(stage, new FrameLayout.LayoutParams(-1, -1)); addView(mid, new LayoutParams(-1, 0, 1));
    LinearLayout dock = new LinearLayout(c); dock.setOrientation(VERTICAL); dock.setBackgroundColor(k.field); dock.setPadding(k.dp(10), k.dp(8), k.dp(10), k.dp(10));
    LinearLayout r1 = row(); bGuide = add(r1, k.button("Guided", new OnClickListener() { @Override public void onClick(View v) { mode(false); } }), 1); bWord = add(r1, k.button("One word", new OnClickListener() { @Override public void onClick(View v) { mode(true); } }), 1);
    bBio = add(r1, k.button("Bionic", new OnClickListener() { @Override public void onClick(View v) { bionic = !bionic; Prefs.of(getContext()).edit().putBoolean("bionic", bionic).apply(); pane.build(); marks(); } }), 1); dock.addView(r1);
    LinearLayout r2 = row(); r2.setPadding(0, k.dp(8), 0, 0); add(r2, k.button("−", new OnClickListener() { @Override public void onClick(View v) { speed(-10); } }), 0).setContentDescription("Slower");
    pace = k.text("", 16, k.ink, true); pace.setGravity(android.view.Gravity.CENTER); LayoutParams pl = new LayoutParams(k.dp(76), -2); r2.addView(pace, pl);
    add(r2, k.button("+", new OnClickListener() { @Override public void onClick(View v) { speed(10); } }), 0).setContentDescription("Faster");
    add(r2, k.button("Repeat", new OnClickListener() { @Override public void onClick(View v) { repeat(); } }), 0).setContentDescription("Repeat the last sentence");
    go = add(r2, k.button("Start", new OnClickListener() { @Override public void onClick(View v) { toggle(); } }), 1); go.setTextSize(18); dock.addView(r2); addView(dock);
    speed(0); load();
  }
  private LinearLayout row() { LinearLayout r = new LinearLayout(getContext()); r.setGravity(android.view.Gravity.CENTER_VERTICAL); return r; }
  private TextView add(LinearLayout r, TextView v, float w) { LayoutParams p = new LayoutParams(w > 0 ? 0 : -2, -2, w); p.setMargins(k.dp(3), 0, k.dp(3), 0); r.addView(v, p); return v; }
  @Override public WindowInsets onApplyWindowInsets(WindowInsets i) { setPadding(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(), i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom()); return i.consumeSystemWindowInsets(); }
  @Override public boolean dispatchKeyEvent(KeyEvent e) { if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) { if (e.getAction() == KeyEvent.ACTION_UP) shut(); return true; } return super.dispatchKeyEvent(e); }
  @Override protected void onDetachedFromWindow() { h.removeCallbacks(next); run = false; super.onDetachedFromWindow(); }
  @Override protected void onWindowVisibilityChanged(int v) { super.onWindowVisibilityChanged(v); if (v != VISIBLE && go != null) pause(); }
  private void shut() { pause(); onClose.run(); }

  private Core.Section s() { return secs.get(sec); }
  private void load() { Core.chunk(s(), word ? 0 : 18); pane.build(); scroll.scrollTo(0, 0); marks(); }
  private void marks() {
    k.fill(bGuide, !word); k.fill(bWord, word); k.fill(bBio, bionic); k.fill(go, true); go.setText(run ? "Pause" : at > 0 || sec > 0 ? "Resume" : "Start");
    scroll.setVisibility(word ? GONE : VISIBLE); stage.setVisibility(word ? VISIBLE : GONE);
    int left = -at; for (int i = sec; i < secs.size(); i++) left += secs.get(i).words.size(); info.setText(left + " words, " + (left < wpm ? "under a minute" : "about " + Math.round(left / (float) wpm) + " min")); show();
  }
  private void show() { int[] c = s().chunks.get(s().chunkAt(at)); if (word) stage.set(s().words.get(c[0]).s); else pane.mark(c); }
  private void mode(boolean w) { pause(); word = w; Prefs.of(getContext()).edit().putBoolean("word", w).apply(); Core.chunk(s(), w ? 0 : 18); marks(); }
  private void speed(int d) { wpm = Math.max(100, Math.min(700, wpm + d)); if (d != 0) Prefs.of(getContext()).edit().putInt("wpm", wpm).apply(); pace.setText(wpm + "\nwpm"); }
  private void resize(int d) { size = Math.max(16, Math.min(40, size + d)); Prefs.of(getContext()).edit().putInt("size", size).apply(); pane.build(); show(); }
  private void toggle() { if (run) pause(); else { run = true; setKeepScreenOn(true); marks(); wait(s().chunkAt(at)); } }
  private void pause() { h.removeCallbacks(next); if (run) { run = false; setKeepScreenOn(false); marks(); } }
  private void wait(int c) { h.removeCallbacks(next); h.postDelayed(next, Core.millis(s(), c, wpm)); }
  private void step() {
    if (!run) return; int c = s().chunkAt(at) + 1;
    if (c < s().chunks.size()) { at = s().chunks.get(c)[0]; show(); wait(c); return; }
    if (sec + 1 < secs.size()) { sec++; at = 0; load(); wait(0); return; }
    pause(); sec = 0; at = 0; load(); go.setText("Read again"); info.setText("Finished. What was the main point?");
  }
  private void repeat() { jump(s().sentenceBack(at)); }
  private void jump(int i) { at = i; show(); if (run) wait(s().chunkAt(at)); }

  /** The text, with the highlighter drawn behind it. */
  private final class Pane extends View {
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG); private final Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private StaticLayout lay; private int[] on; private float downX, downY; private final int px = k.dp(20), py = k.dp(14);
    Pane(Context c) { super(c); tp.setColor(k.ink); hp.setColor(k.mark); }
    void build() { lay = null; requestLayout(); invalidate(); }
    private void ensure(int w) { int in = Math.max(1, Math.min(w - 2 * px, k.dp(560))); if (lay != null && lay.getWidth() == in) return;
      tp.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size, getResources().getDisplayMetrics())); SpannableString t = new SpannableString(s().text);
      if (bionic) for (Core.Word x : s().words) for (int[] b : Core.bold(x.s)) t.setSpan(new StyleSpan(Typeface.BOLD), x.from + b[0], x.from + b[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      lay = StaticLayout.Builder.obtain(t, 0, t.length(), tp, in).setLineSpacing(0, 1.4f).build(); }
    @Override protected void onMeasure(int ws, int hs) { int w = MeasureSpec.getSize(ws); ensure(w); setMeasuredDimension(w, Math.max(getSuggestedMinimumHeight(), lay.getHeight() + 2 * py)); }
    private int left() { return (getWidth() - lay.getWidth()) / 2; }
    void mark(int[] c) { on = c; invalidate(); post(new Runnable() { @Override public void run() { follow(); } }); }
    private void follow() { if (lay == null || on == null || word) return; int l = lay.getLineForOffset(s().words.get(Math.min(on[0], s().words.size() - 1)).from), y = lay.getLineTop(l) + py, view = scroll.getHeight(), sy = scroll.getScrollY(); if (y < sy + py || y > sy + view * .62f) scroll.smoothScrollTo(0, Math.max(0, (int) (y - view * .25f))); }
    @Override protected void onDraw(Canvas c) { if (lay == null) return; c.save(); c.translate(left(), py);
      if (on != null && on[1] < s().words.size()) { int a = s().words.get(on[0]).from, b = s().words.get(on[1]).to; Paint.FontMetrics fm = tp.getFontMetrics();
        for (int l = lay.getLineForOffset(a); l <= lay.getLineForOffset(b - 1); l++) { int x = Math.max(a, lay.getLineStart(l)), y = Math.min(b, lay.getLineVisibleEnd(l)); if (y <= x) continue; float x0 = lay.getPrimaryHorizontal(x), x1 = y == lay.getLineEnd(l) ? lay.getLineRight(l) : lay.getPrimaryHorizontal(y), base = lay.getLineBaseline(l); r.set(Math.min(x0, x1) - k.dp(4), base + fm.ascent, Math.max(x0, x1) + k.dp(4), base + fm.descent); c.drawRoundRect(r, k.dp(5), k.dp(5), hp); } }
      lay.draw(c); c.restore(); }
    @Override public boolean onTouchEvent(MotionEvent e) { if (e.getAction() == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); return true; } if (e.getAction() == MotionEvent.ACTION_UP && Math.hypot(e.getX() - downX, e.getY() - downY) < k.dp(10)) { performClick(); tap(e.getX() - left(), e.getY() - py); } return true; }
    @Override public boolean performClick() { return super.performClick(); }
    private void tap(float x, float y) { if (lay == null) return; int o = lay.getOffsetForHorizontal(lay.getLineForVertical((int) y), x); List<Core.Word> ws = s().words; for (int i = 0; i < ws.size(); i++) if (ws.get(i).to >= o) { jump(i); return; } }
  }

  /** One word at a time, with the letter to look at held in one spot. */
  private final class Stage extends View {
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG); private final Paint tick = new Paint(); private String w = "";
    Stage(Context c) { super(c); tick.setColor(k.hot); }
    void set(String s) { w = s; setContentDescription(s); invalidate(); }
    @Override protected void onDraw(Canvas c) { if (w.isEmpty()) return; float cx = getWidth() * .38f, cy = getHeight() * .46f; int p = Core.pivot(w); String a = w.substring(0, p), b = w.substring(p, p + 1), d = w.substring(p + 1); float z = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size * 2f, getResources().getDisplayMetrics()), wa, wb, wd;
      do { tp.setTextSize(z); wa = tp.measureText(a); wb = tp.measureText(b); wd = tp.measureText(d); z *= .92f; } while (z > k.dp(12) && (wa + wb / 2 > cx - k.dp(8) || wd + wb / 2 > getWidth() - cx - k.dp(8)));
      float h2 = k.dp(52); c.drawRect(cx - k.dp(1), cy - h2 - k.dp(20), cx + k.dp(1), cy - h2, tick); c.drawRect(cx - k.dp(1), cy + h2, cx + k.dp(1), cy + h2 + k.dp(20), tick);
      Paint.FontMetrics fm = tp.getFontMetrics(); float y = cy - (fm.ascent + fm.descent) / 2; tp.setColor(k.ink); c.drawText(a, cx - wb / 2 - wa, y, tp); c.drawText(d, cx + wb / 2, y, tp); tp.setColor(k.hot); c.drawText(b, cx - wb / 2, y, tp); }
  }
}
