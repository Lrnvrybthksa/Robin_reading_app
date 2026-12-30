package app.rapido.reader;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import java.util.List;

/** Opens text sent from the share menu, the text-selection menu or the clipboard. Needs no permission. */
public final class ReadActivity extends Activity {
  static final String EXTRA = "app.rapido.reader.TEXT";
  @Override protected void onCreate(Bundle b) { super.onCreate(b); Intent i = getIntent(); CharSequence t = i.getCharSequenceExtra(EXTRA); if (t == null) t = i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT); if (t == null) t = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
    String s = t == null ? "" : t.toString().trim(); List<String> p = Core.tidy(s);
    if (p.isEmpty()) { toast("There was no text to read."); return; } if (s.matches("https?://\\S+")) { toast("That app shared only a link. Open the page and tap the floating button."); return; }
    setContentView(new ReaderView(this, p, new Runnable() { @Override public void run() { finish(); } })); }
  private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); finish(); }
}
