package ink.glance.study;

import java.nio.file.*;
import java.util.*;

class Check {
  public static void main(String[] args) throws Exception {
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
        assert image.getWidth() == 768 && image.getHeight() == 1152;
      }
    System.out.println("9 illustrations decoded. Role templates and stages OK.");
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
