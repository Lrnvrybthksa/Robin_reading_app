package app.rapido.reader;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

/** Robin's colours and buttons, in light and dark. */
final class Look {
  final int bg, ink, soft, field, line, mark, btn, btnInk, hot; private final float d; private final Context c;
  Look(Context c) { this.c = c; d = c.getResources().getDisplayMetrics().density;
    boolean n = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    bg = n ? 0xff08191c : 0xffffffff; ink = n ? 0xffe6f5f4 : 0xff07262b; soft = n ? 0xff9dbabc : 0xff4a6468; field = n ? 0xff0f282c : 0xffeefafa; line = n ? 0xff2c5257 : 0xffa9c4c6;
    mark = n ? 0xff17737a : 0xff8ff0ec; btn = n ? 0xff52e0dc : 0xff07262b; btnInk = n ? 0xff07262b : 0xffffffff; hot = n ? 0xffff8590 : 0xffc81e3a; }
  int dp(float v) { return Math.round(v * d); }
  TextView text(String s, float sp, int color, boolean bold) { TextView t = new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(color); if (bold) t.setTypeface(Typeface.DEFAULT_BOLD); return t; }
  TextView button(String s, View.OnClickListener l) { TextView t = text(s, 16, ink, false); t.setGravity(Gravity.CENTER); t.setMinHeight(dp(48)); t.setMinWidth(dp(48)); t.setPadding(dp(10), dp(6), dp(10), dp(6)); t.setClickable(true); t.setFocusable(true); t.setOnClickListener(l); fill(t, false); return t; }
  void fill(TextView t, boolean on) { GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(8)); g.setColor(on ? btn : 0); if (!on) g.setStroke(dp(1.5f), line); GradientDrawable m = new GradientDrawable(); m.setCornerRadius(dp(8)); m.setColor(0xffffffff);
    t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x4452e0dc), g, m)); t.setTextColor(on ? btnInk : ink); t.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT); }
}
