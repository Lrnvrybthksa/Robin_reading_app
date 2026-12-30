package app.rapido.reader;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
  private Prefs() {}
  static SharedPreferences of(Context c) { return c.getSharedPreferences("rapido", Context.MODE_PRIVATE); }
  static int wpm(Context c) { return of(c).getInt("wpm", 220); }
  static boolean bionic(Context c) { return of(c).getBoolean("bionic", true); }
  static boolean word(Context c) { return of(c).getBoolean("word", false); }
  static int size(Context c) { return of(c).getInt("size", 22); }
  static boolean shown(Context c) { return of(c).getBoolean("shown", true); }
}
