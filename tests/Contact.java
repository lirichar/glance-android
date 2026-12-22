package ink.glance.study;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.List;
import javax.imageio.ImageIO;

// A compact word-by-word proof for checking the three character variants and subject placement.
class Contact {
  public static void main(String[] args) throws Exception {
    List<String> words = Files.readAllLines(Paths.get("assets/course.txt"));
    Path target = Paths.get("out", "sheets");
    Files.createDirectories(target);
    int width = 240, height = 360, step = 260;
    for (int start = 0; start < 46; start += 6) {
      int columns = Math.min(6, 46 - start);
      BufferedImage page =
          new BufferedImage(124 + columns * step, 1260, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = page.createGraphics();
      g.setColor(Color.WHITE);
      g.fillRect(0, 0, page.getWidth(), page.getHeight());
      g.setColor(new Color(25, 25, 25));
      g.setRenderingHint(
          RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      int total = 0;
      for (int r = 0; r < 3; r++) {
        g.setFont(new Font("Microsoft YaHei", Font.BOLD, 21));
        g.drawString(Club.NAMES[r], 18, 145 + r * 382);
        for (int j = 0; j < columns; j++) {
          int i = j + start, x = 124 + j * step, y = 94 + r * 382;
          String[] a = words.get(i).split(" ");
          if (r == 0) {
            g.setFont(new Font("Microsoft YaHei", Font.BOLD, 26));
            g.drawString(a[0] + "   " + a[3], x, 44);
            g.setFont(new Font("Microsoft YaHei", Font.PLAIN, 18));
            g.drawString(a[5] + "    " + a[6], x, 73);
          }
          Path source = Paths.get("out", "moss", "study-" + r + "-" + i + ".png");
          if (!Files.exists(source)) continue;
          BufferedImage pic = ImageIO.read(source.toFile());
          g.drawImage(pic, x, y, width, height, null);
          pic.flush();
          total++;
        }
      }
      if (total == columns * 3)
        ImageIO.write(
            page,
            "jpg",
            target
                .resolve(String.format("Glance-%02d-%02d.jpg", start + 1, start + columns))
                .toFile());
      g.dispose();
      page.flush();
    }
  }
}
