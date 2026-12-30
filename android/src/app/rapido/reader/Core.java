package app.rapido.reader;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The reading engine. No Android classes, so it can be tested on any computer. */
final class Core {
  private Core() {}

  static final class Word { String s; int para, from, to; boolean end; double k; }
  static final class Section {
    String text; final List<Word> words = new ArrayList<>(); final List<int[]> chunks = new ArrayList<>();
    /** The chunk that holds word i. */
    int chunkAt(int i) { for (int c = 0; c < chunks.size(); c++) if (chunks.get(c)[1] >= i) return c; return Math.max(0, chunks.size() - 1); }
    /** First word of the sentence before the one at i, or of this one if i is well inside it. */
    int sentenceBack(int i) { int j = Math.max(0, i - 1); if (j > 0 && words.get(j).end) j--; while (j > 0 && !words.get(j - 1).end && words.get(j - 1).para == words.get(j).para) j--; return j; }
  }

  /** One piece of text found on the screen. */
  static final class Piece { final String text; final int block, top, bottom; final boolean web, visible;
    Piece(String text, int block, int top, int bottom, boolean web, boolean visible) { this.text = text; this.block = block; this.top = top; this.bottom = bottom; this.web = web; this.visible = visible; } }

  static int count(String s) { s = s.trim(); return s.isEmpty() ? 0 : s.split("\\s+").length; }
  private static final Pattern END = Pattern.compile("[.!?…][\"”’)\\]]*$");
  static boolean ends(String s) { return END.matcher(s.trim()).find(); }

  /** Joins the pieces of a screen into paragraphs and drops menus, buttons and labels. */
  static List<String> paragraphs(List<Piece> in) {
    boolean reached = false; // a browser also lists what you already scrolled past: skip it
    List<String> out = new ArrayList<>(); StringBuilder cur = null; Piece prev = null;
    for (Piece p : in) {
      if (p.web && p.visible) reached = true; if (!p.visible && !reached) continue;
      String t = p.text.replace('\u00a0', ' ').trim(); if (t.isEmpty()) continue;
      boolean join = false;
      if (prev != null && prev.web && p.web && prev.block == p.block) {
        boolean sameLine = p.visible && prev.visible && p.top < prev.bottom && p.bottom > prev.top;
        char c = t.charAt(0); join = sameLine || !ends(prev.text) || Character.isLowerCase(c) || ",.;:!?)”’".indexOf(c) >= 0;
      }
      if (join) { if (",.;:!?)”’".indexOf(t.charAt(0)) < 0) cur.append(' '); cur.append(t); }
      else { flush(out, cur); cur = new StringBuilder(t); }
      prev = p;
    }
    flush(out, cur); return out;
  }
  private static void flush(List<String> out, StringBuilder b) {
    if (b == null) return;
    for (String p : tidy(b.toString())) { if (count(p) < 4) continue; if (!out.isEmpty() && out.get(out.size() - 1).equals(p)) continue; out.add(p); }
  }

  private static String re(String s, String p, String r) { return Pattern.compile(p, Pattern.MULTILINE).matcher(s).replaceAll(r); }

  /** Splits text into paragraphs and removes the Markdown symbols that AI replies carry. */
  static List<String> tidy(String s) {
    s = s.replace("\r\n", "\n").replace('\r', '\n').replace("\u00ad", "").replaceAll("[ \\t\\u00a0]+", " ").trim();
    boolean gaps = Pattern.compile("\\n\\s*\\n").matcher(s).find();
    s = re(s, "^ ?```.*$", ""); s = re(s, "^ ?(?:[-*_] ?){3,}$", ""); s = re(s, "^ ?#{1,6} +(.+?)#* ?$", "\n$1\n"); s = re(s, "^ ?> ?", "");
    s = re(s, "^ ?[-*+•] +", "\n"); s = re(s, "^ ?(\\d{1,2}[.)]) +", "\n$1 "); s = re(s, "!?\\[([^\\]\\n]+)\\]\\([^)\\s]+\\)", "$1");
    s = re(s, "(\\*\\*|__)(?=\\S)(.+?)\\1", "$2"); s = re(s, "`([^`\\n]+)`", "$1");
    List<String> out = new ArrayList<>();
    for (String p : s.trim().split(gaps ? "\\n\\s*\\n+" : "\\n+")) { p = p.replaceAll("\\s*\\n\\s*", " ").trim(); if (!p.isEmpty()) out.add(p); }
    return out;
  }

  /** Short sections, so a long article stays quick to draw. */
  static List<Section> sections(List<String> paras) {
    List<Section> out = new ArrayList<>(); List<String> cur = new ArrayList<>(); int n = 0;
    for (String p : pieces(paras)) { int k = count(p); if (n > 0 && n + k > 400) { out.add(build(cur)); cur = new ArrayList<>(); n = 0; } cur.add(p); n += k; }
    if (!cur.isEmpty()) out.add(build(cur)); return out;
  }
  private static List<String> pieces(List<String> paras) {
    List<String> out = new ArrayList<>();
    for (String p : paras) { StringBuilder b = new StringBuilder(); int n = 0;
      for (String w : p.trim().split("\\s+")) { if (w.isEmpty()) continue; if (b.length() > 0) b.append(' '); b.append(w); n++; if (n >= 380 || n >= 130 && ends(w)) { out.add(b.toString()); b.setLength(0); n = 0; } }
      if (b.length() > 0) out.add(b.toString()); }
    return out;
  }
  static Section build(List<String> paras) {
    Section s = new Section(); StringBuilder b = new StringBuilder();
    for (int p = 0; p < paras.size(); p++) { if (p > 0) b.append("\n\n"); boolean first = true;
      for (String w : paras.get(p).trim().split("\\s+")) { if (!first) b.append(' '); first = false; Word x = new Word(); x.s = w; x.para = p; x.from = b.length(); b.append(w); x.to = b.length(); x.end = ends(w); s.words.add(x); } }
    s.text = b.toString(); double sum = 0; int n = s.words.size();
    for (int i = 0; i < n; i++) { Word x = s.words.get(i); char c = x.s.charAt(x.s.length() - 1); x.k = .6 + Math.min(20, x.s.length()) * .08 + (x.end ? .7 : ",;:—–".indexOf(c) >= 0 ? .35 : 0) + (i + 1 < n && s.words.get(i + 1).para != x.para ? .4 : 0); sum += x.k; }
    for (Word x : s.words) x.k *= n / sum; chunk(s, 18); return s;
  }
  /** Groups words into phrases of about lim letters. lim 0 gives one word at a time. */
  static void chunk(Section s, int lim) {
    s.chunks.clear(); int a = 0, n = 0;
    for (int i = 0; i < s.words.size(); i++) { Word x = s.words.get(i);
      if (i > a && (lim == 0 || n + x.s.length() + 1 > lim || s.words.get(i - 1).end || s.words.get(i - 1).para != x.para)) { s.chunks.add(new int[]{a, i - 1}); a = i; n = 0; }
      n += x.s.length() + 1; }
    if (!s.words.isEmpty()) s.chunks.add(new int[]{a, s.words.size() - 1});
  }
  static long millis(Section s, int chunk, int wpm) { double k = 0; int[] c = s.chunks.get(chunk); for (int i = c[0]; i <= c[1]; i++) k += s.words.get(i).k; return Math.max(40, Math.round(k * 60000 / wpm)); }

  private static final Pattern LETTERS = Pattern.compile("[\\p{L}\\p{M}\\p{N}'’]+");
  /** Start and end of each bold run in a word: the first half of every group of letters. */
  static List<int[]> bold(String w) {
    List<int[]> out = new ArrayList<>(); Matcher m = LETTERS.matcher(w);
    while (m.find()) { int len = m.end() - m.start(), k = len < 2 ? 1 : Math.min((len + 1) / 2, len > 3 ? len - 1 : len); out.add(new int[]{m.start(), m.start() + k}); }
    return out;
  }
  /** The letter to look at in one-word mode. */
  static int pivot(String w) { int lead = 0; while (lead < w.length() && !Character.isLetterOrDigit(w.charAt(lead))) lead++; int n = w.length() - lead; if (n <= 0) return 0; return Math.min(w.length() - 1, lead + (n < 2 ? 0 : n < 6 ? 1 : n < 10 ? 2 : n < 14 ? 3 : 4)); }
}
