package ink.glance.study;

// Coordinates use a 1000 x 2100 page. The default layout leaves the lower 16% free.
final class Caption {
  interface Surface {
    void fade(int start, int end);

    void panel(int x, int y, int w, int h);

    void rule(int x, int y, int x2, int y2);

    void label(
        String value,
        int x,
        int baseline,
        int width,
        int size,
        boolean bold,
        boolean centered,
        int color);
  }

  static final int INK = 0xff111316, GRAY = 0xff464950;
  static final int FULL = 0, JAPANESE = 1, SCENE = 2, AUTO = 3;

  static void paintStudy(
      Surface s, String[] a, String katakana, boolean card, int shift, int hint) {
    if (hint == SCENE) return;
    if (katakana == null) {
      int y = Placement.BASE + shift - 320;
      if (card) s.panel(43, y, 914, 320);
      else s.fade(y - 100, y + 35);
      boolean full = hint == FULL;
      s.label(a[3], 78, y + 80, full ? 490 : 842, 62, true, false, INK);
      if (full) s.label(a[6], 590, y + 77, 325, 45, true, false, INK);
      if (!a[4].isEmpty()) s.label(a[4], 80, y + 133, 830, 35, false, false, GRAY);
      s.rule(80, y + 151, 920, y + 151);
      for (int j = 0; j < (full ? 2 : 1); j++) {
        String line = a[7 + j];
        int base = y + 205 + 70 * j;
        if (line.length() <= (j == 0 ? 40 : 22))
          s.label(line, 80, base, 835, j == 0 ? 43 : 39, false, false, j == 0 ? INK : GRAY);
        else {
          int split = line.length() / 2;
          if (Character.isLowSurrogate(line.charAt(split))) split++;
          s.label(line.substring(0, split), 80, base - 18, 835, 32, false, false, INK);
          s.label(line.substring(split), 80, base + 16, 835, 32, false, false, INK);
        }
      }
      return;
    }
    if (hint != JAPANESE) {
      paint(s, a, katakana, card, shift);
      return;
    }
    int y = Placement.BASE + shift - 250;
    if (card) s.panel(43, y, 914, 250);
    else s.fade(y - 122, y + 60);
    s.label(a[0] + "  " + a[1], 68, y + 88, 225, 70, true, true, INK);
    s.rule(305, y + 30, 305, y + 100);
    s.label(
        a[3] + (a[3].equals(a[4]) ? "" : "    " + a[4]), 340, y + 83, 560, 54, true, false, INK);
    String text = a[7].replace('\n', ' ');
    int split = (text.length() + 1) / 2;
    if (text.length() <= 18) s.label(text, 80, y + 183, 840, 48, false, false, INK);
    else {
      if (Character.isLowSurrogate(text.charAt(split))) split++;
      s.label(text.substring(0, split), 80, y + 157, 840, 42, false, false, INK);
      s.label(text.substring(split), 80, y + 211, 840, 42, false, false, INK);
    }
  }

  static int height(String[] a) {
    if (a[3].length() <= 2
        && a[4].length() <= 3
        && a[7].length() <= 13
        && a[8].length() + a[6].length() <= 13) return 250;
    return 178 + 51 * ((a[7].length() > 18 ? 2 : 1) + (a[8].length() > 20 ? 2 : 1));
  }

  static void paint(Surface s, String[] a, String katakana, boolean card, int shift) {
    int y = 1512 + shift;
    String sounds = a[4] + "   /   " + katakana + "    " + a[5];
    int h = height(a);
    if (h != 250) {
      y = 1762 + shift - h;
      if (card) s.panel(43, y, 914, h);
      else s.fade(y - 126, y + 50);
      s.label(a[0] + " " + a[1] + "  " + a[2], 83, y + 65, 258, 56, true, false, INK);
      s.rule(373, y + 24, 373, y + 71);
      s.label(a[3] + "   ·   " + a[6], 412, y + 64, 498, 51, true, false, INK);
      s.label(sounds, 83, y + 124, 834, 42, false, false, GRAY);
      int line = y + 192;
      for (int index : new int[] {7, 8}) {
        String phrase = a[index].replace('\n', ' ');
        int lines = phrase.length() > (index == 7 ? 18 : 20) ? 2 : 1;
        int split = (phrase.length() + 1) / 2;
        if (split < phrase.length() && Character.isLowSurrogate(phrase.charAt(split))) split++;
        for (int j = 0; j < lines; j++) {
          String part =
              lines == 1 ? phrase : (j == 0 ? phrase.substring(0, split) : phrase.substring(split));
          s.label(part, 83, line, 834, index == 7 ? 44 : 39, false, false, index == 7 ? INK : GRAY);
          line += 51;
        }
      }
      return;
    }
    if (card) {
      s.panel(43, y, 914, 250);
      s.label(a[0], 72, y + 132, 180, 114, true, true, INK);
      s.label(a[1] + "   " + a[2], 72, y + 203, 180, 47, false, true, GRAY);
      s.rule(278, y + 35, 278, y + 215);
      s.label(a[3], 316, y + 76, 163, 59, true, false, INK);
      s.label(
          sounds,
          316 + Math.min(a[3].length() * 62 + 22, 183),
          y + 73,
          610 - Math.min(a[3].length() * 62 + 22, 183),
          42,
          false,
          false,
          INK);
      s.label(a[7], 316, y + 150, 604, 46, false, false, INK);
      s.label(a[6] + "   ·   " + a[8], 316, y + 211, 604, 39, false, false, GRAY);
    } else {
      s.fade(y - 122, y + 68);
      s.label(a[0] + "  " + a[1] + "    " + a[2], 65, y + 76, 300, 65, true, false, INK);
      s.rule(367, y + 19, 367, y + 79);
      s.label(a[3] + "    " + sounds, 404, y + 71, 535, 49, true, false, INK);
      s.label(a[7], 69, y + 164, 862, 50, false, false, INK);
      s.label(a[6] + "    ·    " + a[8], 69, y + 228, 862, 40, false, false, GRAY);
    }
  }
}
