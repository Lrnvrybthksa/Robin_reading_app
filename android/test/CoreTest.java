package app.rapido.reader;

import java.util.*;

public final class CoreTest {
  static int n; static void is(Object a, Object b) { n++; if (!a.equals(b)) throw new AssertionError("got  " + a + "\nwant " + b); }
  static Core.Piece p(String t, int b, int y0, int y1, boolean web, boolean vis) { return new Core.Piece(t, b, y0, y1, web, vis); }
  public static void main(String[] x) {
    is(Core.tidy("## Plan\n\nHere is **the idea** and `code`, see [this](https://a.b/c).\n\n- one thing\n- two things\n\n1. First\n2. Second\n\n---").toString(), "[Plan, Here is the idea and code, see this., one thing, two things, 1. First, 2. Second]");
    is(Core.tidy("Line one\nLine two").toString(), "[Line one, Line two]");
    is(Core.tidy("costs $5 and a\\b stays"  ).toString(), "[costs $5 and a\\b stays]");
    // web page: text hidden above is skipped, a link inside a sentence is joined, menus are dropped
    is(Core.paragraphs(Arrays.asList(p("A toolbar label in the browser", 9, 0, 4, false, true), p("An old paragraph far above the screen.", 1, 0, 0, true, false), p("Home", 2, 5, 9, true, true), p("Menu", 3, 5, 9, true, true), p("The Quest headset was made by", 4, 10, 30, true, true), p("Meta", 4, 10, 30, true, true), p(", which also runs", 4, 10, 50, true, true), p("Instagram.", 4, 30, 50, true, true), p("A second paragraph starts right here.", 4, 60, 80, true, true), p("More text that is below the screen.", 5, 0, 0, true, false))).toString(),
      "[A toolbar label in the browser, The Quest headset was made by Meta, which also runs Instagram., A second paragraph starts right here., More text that is below the screen.]");
    is(Core.paragraphs(Arrays.asList(p("Reply", 1, 0, 9, false, true), p("Are you coming to practice tonight?", 1, 10, 20, false, true), p("6:02 PM", 1, 10, 20, false, true), p("Yes, I will be there soon", 1, 30, 40, false, true))).toString(), "[Are you coming to practice tonight?, Yes, I will be there soon]");
    StringBuilder b = new StringBuilder(); for (int i = 0; i < 3000; i++) b.append(i % 11 == 10 ? "stop. " : i % 2 == 0 ? "reading " : "is ");
    List<Core.Section> s = Core.sections(Collections.singletonList(b.toString())); int total = 0; for (Core.Section c : s) { is(c.words.size() <= 400, true); total += c.words.size(); int next = 0; for (int[] k : c.chunks) { is(k[0], next); next = k[1] + 1; } is(next, c.words.size()); long ms = 0; for (int i = 0; i < c.chunks.size(); i++) ms += Core.millis(c, i, 300); is(Math.abs(ms - c.words.size() * 200L) < 400, true); for (Core.Word w : c.words) is(c.text.substring(w.from, w.to), w.s); }
    is(total, 3000);
    Core.Section one = Core.build(Arrays.asList("One two three. Four five six. Seven eight.")); is(one.sentenceBack(4), 3); is(one.sentenceBack(3), 0); is(one.sentenceBack(0), 0); Core.chunk(one, 0); is(one.chunks.size(), 8); is(one.chunkAt(5), 5);
    is(Arrays.toString(Core.bold("“reading,”").get(0)), "[1, 5]"); is(Core.bold("well-known").size(), 2); is(Core.bold("—").size(), 0); is(Core.pivot("a"), 0); is(Core.pivot("reading"), 2); is(Core.pivot("“Hi"), 2); is(Core.pivot("—"), 0); is(Core.count(" "), 0);
    is(Core.sections(Core.tidy("café año niño corazón. ¿Cómo estás?")).get(0).words.size(), 6);
    System.out.println(n + " checks passed");
  }
}
