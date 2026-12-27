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
      for (int i = 0; i < Club.COUNT; i++) {
        String file = Club.sample(role, i);
        assert samples.add(file);
        java.awt.image.BufferedImage image =
            javax.imageio.ImageIO.read(Paths.get("assets", file).toFile());
        assert image.getWidth() >= 768 && image.getWidth() * 3 == image.getHeight() * 2;
      }
    assert samples.size() == 138 && Club.sample(Club.NAMES[0], 46).isEmpty();
    System.out.println(samples.size() + " illustrations decoded. Role templates and stages OK.");
    for (int i = 0; i < 46; i++)
      for (String prefix : new String[] {"k", "w", "s"}) {
        try (javax.sound.sampled.AudioInputStream in =
            javax.sound.sampled.AudioSystem.getAudioInputStream(
                Paths.get("assets", "ja", prefix + i + ".wav").toFile())) {
          assert in.getFormat().getSampleRate() == 24000 && in.getFormat().getChannels() == 1;
          assert in.getFrameLength() > 4800;
          byte[] pcm = in.readAllBytes();
          int peak = 0;
          for (int j = 0; j + 1 < pcm.length; j += 2)
            peak = Math.max(peak, Math.abs((short) ((pcm[j] & 255) | (pcm[j + 1] << 8))));
          assert peak > 1500;
        }
      }
    System.out.println("138 PCM clips checked for format, duration and signal.");
    List<String[]> words = new ArrayList<>();
    for (String row : course) words.add(row.split(" "));
    assert Kana.H.length() == 46 && Kana.K.length() == 46 && Kana.ORDER.length() == 46;
    for (int i = 0; i < 46; i++) {
      assert words.get(i)[0].equals(Kana.ORDER.substring(i, i + 1));
      assert Kana.origin(i, true).contains(words.get(i)[1]);
      assert Kana.origin(i, false).contains(words.get(i)[0]);
      assert !Kana.tip(i).isEmpty() && !Kana.tip(i).startsWith("先听单音");
      String expected = words.get(i)[2];
      assert Kana.matches(expected, expected.toUpperCase(Locale.ROOT));
      assert expected.matches("[aiueokstnhmyrwfc]+");
      assert !Kana.matches(expected, "");
      for (int m : new int[] {0, 1, 2, 3, 5, 7, 8, 9}) {
        for (List<Integer> scopeIds :
            Arrays.asList(
                Arrays.asList(i), Arrays.asList(0, 1, 2, 3, 4), Arrays.asList(4, 44, 45))) {
          List<Integer> answers = Kana.choices(words, scopeIds, i, m, new Random(i));
          int col = Memory.sameSound(m) ? 2 : Memory.COLUMN[m];
          Set<String> unique = new HashSet<>();
          for (int j : answers) unique.add(words.get(j)[col]);
          assert unique.size() == 4 && answers.contains(i);
          if (i < 5 && scopeIds.size() == 5) assert scopeIds.containsAll(answers);
        }
      }
    }
    assert Kana.matches("shi", "si") && Kana.matches("tsu", "tu");
    assert Kana.scheduled(0, 100, false)
        && Kana.scheduled(100, 100, false)
        && !Kana.scheduled(101, 100, false)
        && Kana.scheduled(101, 100, true);
    for (int skill : Memory.MODES) {
      Memory c = new Memory();
      c.review(true, 100, true, -1);
      assert c.passed == 0;
      c.review(true, 100, false, -1);
      assert c.passed == 1 && c.due == 102;
      c.review(true, 101, false, -1);
      assert c.passed == 1 && c.due == 102;
      c = Memory.read(c.save());
      c.review(true, 102, false, -1);
      assert c.passed == 2 && c.due > 103;
      c.review(false, 103, false, 17);
      assert c.passed == 0 && c.retry == 2 && c.wrong == 17;
      c.review(true, 103, false, -1);
      assert c.retry == 2;
      c.review(true, 104, false, -1);
      assert c.retry == 1;
      c.review(true, c.due, false, -1);
      assert c.passed == 2 && c.retry == 0;
    }
    assert !Memory.core(1) && !Memory.core(3) && !Memory.core(6);
    assert Kana.choices(words, Arrays.asList(1, 2, 3, 4), 11, 8, new Random(2), 17).contains(17);
    System.out.println("Six skills, FSRS recall, wrong answers and 1104 choice sets OK.");
    for (String entry : course) {
      String[] word = entry.split(" ");
      for (boolean card : new boolean[] {false, true})
        for (int shift : new int[] {0, -252}) {
          for (int mode : new int[] {Caption.FULL, Caption.JAPANESE, Caption.SCENE}) {
            StringBuilder content = new StringBuilder();
            Caption.paintStudy(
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
                    content.append(text);
                    assert x >= 0 && x + w <= 1000 && y - size > 903 && y + size * .35 < 1764
                        : text;
                  }
                },
                word,
                word[4],
                card,
                shift,
                mode);
            String result = content.toString();
            if (mode == Caption.SCENE) assert result.isEmpty();
            else {
              assert result.contains(word[0])
                  && result.contains(word[1])
                  && result.contains(word[7]);
              assert result.contains(word[2]) == (mode == Caption.FULL);
              assert result.contains(word[8]) == (mode == Caption.FULL);
            }
          }
        }
    }
    System.out.println("552 caption bounds and content checks OK.");
    for (int top = 16; top <= 43; top++) {
      Placement origin = new Placement(top, 0);
      assert origin.drag(Placement.CLOCK, 9999).top == 43;
      assert origin.drag(Placement.CLOCK, -9999).top == 16;
      assert origin.drag(Placement.TEXT, 123).shift == 123;
      assert origin.drag(Placement.TEXT, -84).shift == -84;
      assert origin.drag(Placement.NONE, 99).top == top;
      for (int dy = -2200; dy <= 1100; dy += 10) {
        Placement p = origin.drag(Placement.TEXT, dy);
        assert p.shift == dy && Placement.read(p.encode(), origin).shift == dy;
        assert p.hit(0, top * 21, 250, 90) == Placement.CLOCK;
        assert p.hit(1762 + p.shift - 125, 250, 90) == Placement.TEXT;
        assert p.hit(1762 + p.shift - 300, 382, 90) == Placement.TEXT;

        Placement q = p.drag(Placement.CLOCK, 567);
        assert q.shift == dy;
      }
    }
    System.out.println("9268 drag, hit region and clock boundary cases OK.");
    Placement original = new Placement(28, 0);
    Placement photo = original.change(Placement.IMAGE, 75, -120, 2, 220, 830);
    assert photo.zoom == 2 && photo.x == 355 && photo.y == -362;
    assert photo.size == 1 && photo.shift == 0;
    Placement card = photo.change(Placement.TEXT, 80, -90, .7f, 500, 1762);
    assert card.size == .7f
        && card.shift == -90
        && card.offset == 80
        && card.zoom == 2
        && card.x == 355;
    assert card.hit(580, 1600, 250, 10) == Placement.TEXT;
    assert card.hit(35, 1600, 250, 10) == Placement.NONE;
    String key = Placement.key("a", "い", "art1");
    Map<String, String> layouts = new HashMap<>();
    layouts.put(key, card.theme(0, 1).encode());
    assert !layouts.containsKey(Placement.key("a", "い", "art2"));
    assert !layouts.containsKey(Placement.key("b", "い", "art1"));
    assert !layouts.containsKey(Placement.key("a", "う", "art1"));
    assert Placement.read(layouts.get(key), original).encode().equals(card.theme(0, 1).encode());
    assert Placement.read("oops", original) == original;
    for (int top = 16; top <= 43; top++)
      for (float size : new float[] {.2f, .55f, .9f, 1, 1.25f, 1.45f, 3f}) {
        Placement p =
            new Placement(top, -9999, 1, 0, 10, 9999, -9999, size, 500).bounded(1000, 1200);
        assert p.zoom == 4 && p.x <= 840 && p.y >= -960;
        assert p.size >= .55f && p.size <= 1.45f;
        assert p.offset + 457 * p.widthScale() <= 500;
        assert p.shift == -9999;
      }
    System.out.println("Focal zoom, card and image isolation, persisted layouts and limits OK.");
    int[] weights = {11, 1, 5, 6};
    int[] empty = new int[15];
    Arrays.fill(empty, -1);
    List<Integer> range = Arrays.asList(0, 1, 2);
    int[] plan = Slots.plan(range, weights, empty, 87);
    assert plan.length == 15 && Arrays.equals(plan, Slots.plan(range, weights, plan, 87));
    assert Arrays.stream(plan).filter(x -> x == 0).count() >= 9;
    assert Arrays.stream(plan).noneMatch(x -> x == 3);
    assert Arrays.stream(Slots.plan(Arrays.asList(2), weights, plan, 90)).allMatch(x -> x == 2);
    int[] uniform = new int[46];
    Arrays.fill(uniform, 1);
    List<Integer> large = new ArrayList<>();
    for (int j = 0; j < 46; j++) large.add(j);
    for (int day = 0; day < 100; day++)
      assert Arrays.stream(Slots.plan(large, uniform, empty, day)).distinct().count() == 15;
    System.out.println("15-slot stable weighting, exclusions and range changes OK.");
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
