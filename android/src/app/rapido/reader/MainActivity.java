package app.rapido.reader;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Setup, and a place to try the reader. */
public final class MainActivity extends Activity {
  private Look k; private LinearLayout col; private TextView state, turnOn;
  @Override protected void onCreate(Bundle b) { super.onCreate(b); k = new Look(this); ScrollView sv = new ScrollView(this); sv.setBackgroundColor(k.bg); col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL); col.setPadding(k.dp(20), k.dp(24), k.dp(20), k.dp(32)); sv.addView(col); setContentView(sv);
    say("Robin", 32, true, 0); say("Read what is on your screen at your own pace.", 17, false, 4);
    say("Floating button", 22, true, 28); state = say("", 17, false, 4);
    turnOn = press("Open accessibility settings", true, new View.OnClickListener() { @Override public void onClick(View v) { open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); } });
    say("Find “Robin floating button” there and turn it on. If Android says the setting is restricted: open App info below, tap the three dots at the top, choose “Allow restricted settings”, then try again.", 15, false, 12);
    press("Open App info", false, new View.OnClickListener() { @Override public void onClick(View v) { open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))); } });
    Switch sw = new Switch(this); sw.setText("Show the button"); sw.setTextSize(17); sw.setTextColor(k.ink); sw.setMinHeight(k.dp(52)); sw.setChecked(Prefs.shown(this)); sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { @Override public void onCheckedChanged(CompoundButton v, boolean on) { Prefs.of(MainActivity.this).edit().putBoolean("shown", on).apply(); } }); put(sw, 12);
    say("Tap the button to read the screen. Drag it anywhere. Hold it to come back here.", 15, false, 4);
    say("Without the button", 22, true, 28); say("Select text in an app and choose “Read in Robin” from the menu, or use Share. You can also copy text and read it here.", 17, false, 4);
    press("Read what I copied", false, new View.OnClickListener() { @Override public void onClick(View v) { ClipData c = ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).getPrimaryClip(); CharSequence t = c == null || c.getItemCount() == 0 ? null : c.getItemAt(0).coerceToText(MainActivity.this); if (t == null || t.toString().trim().isEmpty()) Toast.makeText(MainActivity.this, "Copy some text first.", Toast.LENGTH_SHORT).show(); else read(t.toString()); } });
    press("Try a sample", false, new View.OnClickListener() { @Override public void onClick(View v) { read(SAMPLE); } });
    say("Your privacy", 22, true, 28); say("Robin looks at the screen only when you tap the button. It skips password boxes and boxes you type in. Nothing you read is saved, and the app has no internet permission, so it cannot send your text anywhere.", 17, false, 4); }
  @Override protected void onResume() { super.onResume(); state.setText(ButtonService.on ? "It is on. Open any app with text and tap it." : "It is off. Turn it on once and it stays on."); k.fill(turnOn, !ButtonService.on); }
  private void put(View v, int top) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = k.dp(top); col.addView(v, p); }
  private TextView say(String s, float sp, boolean bold, int top) { TextView t = k.text(s, sp, k.ink, bold); t.setLineSpacing(0, 1.15f); put(t, top); return t; }
  private TextView press(String s, boolean on, View.OnClickListener l) { TextView t = k.button(s, l); k.fill(t, on); put(t, 12); return t; }
  private void open(Intent i) { try { startActivity(i); } catch (RuntimeException e) { Toast.makeText(this, "This phone would not open that page. Look in Settings.", Toast.LENGTH_LONG).show(); } }
  private void read(String t) { startActivity(new Intent(this, ReadActivity.class).putExtra(ReadActivity.EXTRA, t.length() > 200000 ? t.substring(0, 200000) : t)); }
  private static final String SAMPLE = "Reading feels smooth, as if your eyes glide along each line. They do not. They jump, stop, and jump again.\n\nEach stop lasts about a quarter of a second, and that is when you take the words in. A moving highlighter gives your eyes the next place to land, so they keep going forward.\n\nStart at a pace that feels easy. When you can say what you just read, press plus and go a little faster.";
}
