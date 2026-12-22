package ink.glance.study;

import java.nio.file.*;
import java.util.*;

class Check {
  public static void main(String[] args) throws Exception {
    String date = "2026-12-22", scope = "あいうえお";
    String data = Round.save(date, scope, "いうあおえ", 2, 1);
    Round saved = Round.read(data, date, scope, "おえういあ");
    assert saved != null
        && saved.position == 2
        && saved.correct == 1
        && saved.questions.get(2) == 4;
    assert Round.read(data, "2026-12-23", scope, scope) == null;
    assert Round.read(data, date, "あいう", scope) == null;
    assert Round.read(Round.save(date, scope, "ああ", 1, 1), date, scope, scope) == null;
    assert Round.read(Round.save(date, scope, "いう", 2, 1), date, scope, scope) == null;
    assert Round.remaining(0, false) == 2
        && Round.remaining(2, true) == 1
        && Round.remaining(1, true) == 0;
    assert Round.remaining(1, false) == 2;
    List<String> course = Files.readAllLines(Paths.get("assets/course.txt"));
    assert course.size() == 46;
    Set<String> keys = new HashSet<>();
    for (String line : course) {
      String[] a = line.split(" ");
      assert a.length == 9 : line;
      assert keys.add(a[0]);
      assert a[0].charAt(0) + 96 == a[1].charAt(0);
      assert a[4].contains(a[0]) : line;
    }
    assert Club.stage(0).equals("初识") && Club.stage(3).equals("熟悉") && Club.stage(10).equals("亲近");
    assert Club.format("{scene}{action}{expression}", "海边", "看海", 2).startsWith("海边看海");
    assert !Club.format("{scene}{action}{expression}", "海边", "看海", 2).contains("{");
    assert Club.sample("custom", 1).isEmpty();
    Set<String> samples = new HashSet<>();
    for (String role : Club.NAMES)
      for (int i = 0; i < 3; i++) {
        String file = Club.sample(role, i);
        assert samples.add(file);
        java.awt.image.BufferedImage image =
            javax.imageio.ImageIO.read(Paths.get("assets", file).toFile());
        assert image.getWidth() >= 768 && image.getWidth() * 3 == image.getHeight() * 2;
      }
    System.out.println("9 illustrations decoded. Role templates and stages OK.");
    for (int col : new int[] {2, 3, 1, 6}) {
      List<String> labels = new ArrayList<>();
      for (String row : course) labels.add(row.split(" ")[col]);
      for (int i = 0; i < 46; i++) {
        List<Integer> answers = Round.options(labels, i, new Random(i));
        Set<String> unique = new HashSet<>();
        for (int j : answers) unique.add(labels.get(j));
        assert unique.size() == 4 && answers.contains(i);
      }
    }
    System.out.println("Round resume, scope, retry and 184 question sets OK.");
    for (String entry : course) {
      String[] word = entry.split(" ");
      for (boolean card : new boolean[] {false, true})
        for (int shift : new int[] {0, -252}) {
          Caption.paint(
              new Caption.Surface() {
                public void fade(int start, int end) {
                  assert start > 903 && end < 1764;
                }

                public void panel(int x, int y, int w, int h) {
                  assert y > 903 && y + h <= 1764;
                }

                public void rule(int x, int y, int x2, int y2) {
                  assert y > 903 && y2 <= 1764;
                }

                public void label(
                    String text,
                    int x,
                    int y,
                    int w,
                    int size,
                    boolean bold,
                    boolean centered,
                    int color) {
                  assert x >= 0 && x + w <= 1000 && y - size > 903 && y + size * .35 < 1764 : text;
                }
              },
              word,
              word[4],
              card,
              shift);
        }
    }
    System.out.println("184 caption bounds checks OK.");
    for (int top = 16; top <= 43; top++) {
      Placement origin = new Placement(top, 0);
      assert origin.drag(Placement.CLOCK, 9999).top == 43;
      assert origin.drag(Placement.CLOCK, -9999).top == 16;
      assert origin.drag(Placement.TEXT, 123).shift == 0;
      assert origin.drag(Placement.TEXT, -84).shift == -84;
      assert origin.drag(Placement.NONE, 99).top == top;
      for (int dy = -1600; dy <= 100; dy += 10) {
        Placement p = origin.drag(Placement.TEXT, dy);
        assert p.shift <= 0 && Placement.BASE + p.shift - 382 - 126 > top * 21;
        assert p.hit(top * 21, 250, 90) == Placement.CLOCK;
        assert p.hit(1762 + p.shift - 125, 250, 90) == Placement.TEXT;
        assert p.hit(1762 + p.shift - 300, 382, 90) == Placement.TEXT;
        assert p.hit(1980, 250, 90) == Placement.NONE;
        Placement q = p.drag(Placement.CLOCK, 567);
        assert Placement.BASE + q.shift - 382 - 126 > q.top * 21;
      }
    }
    System.out.println("4788 drag, hit region and clock boundary cases OK.");
    assert Learning.update(95, true) == 100;
    assert Learning.update(20, false) == 0;
    assert Learning.update(60, false) == 30;
    int[] w = {Learning.weight(1, 0), Learning.weight(0, 0), Learning.weight(6, 100)};
    Random random = new Random(42);
    int[] count = new int[3];
    for (int j = 0; j < 10000; j++) {
      count[Learning.pick(Arrays.asList(0, 1, 2), -1, w, random)]++;
      assert Learning.pick(Arrays.asList(0, 1, 2), 0, w, random) != 0;
      assert Learning.pick(Arrays.asList(2), 2, w, random) == 2;
    }
    assert count[0] > count[1] && count[1] > count[2];
    System.out.println("46 entries OK. Weak / unseen / mastered: " + Arrays.toString(count));
  }
}
