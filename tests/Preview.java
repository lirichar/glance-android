package ink.glance.study;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.*;
import java.nio.file.*;
import javax.imageio.ImageIO;

class Preview {
  static void line(Graphics2D g, String text, int y, int size, boolean bold) {
    Font font = new Font("Microsoft YaHei", bold ? Font.BOLD : Font.PLAIN, size);
    if (font.canDisplayUpTo(text) != -1)
      font = new Font("Dialog", bold ? Font.BOLD : Font.PLAIN, size);
    int width = g.getFontMetrics(font).stringWidth(text);
    g.setFont(width > 810 ? font.deriveFont(size * 810f / width) : font);
    g.drawString(text, 95, y);
  }

  public static void main(String[] args) throws Exception {
    var words = Files.readAllLines(Paths.get("assets/course.txt"));
    for (int width : new int[] {1080, 1440}) {
      int height = width == 1080 ? 2340 : 3088;
      File dir = new File("out/wallpapers/" + (width == 1080 ? "S23" : "S23-Ultra"));
      dir.mkdirs();
      BufferedImage proof = new BufferedImage(940, 690, BufferedImage.TYPE_INT_RGB);
      Graphics2D p = proof.createGraphics();
      p.setColor(new Color(0xe7e7e7));
      p.fillRect(0, 0, 940, 690);
      p.setRenderingHint(
          RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
      for (int r = 0; r < 3; r++)
        for (int i = 0; i < 3; i++) {
          var a = words.get(i).split(" ");
          var source = ImageIO.read(new File("assets", Club.sample(Club.NAMES[r], i)));
          var out = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
          Graphics2D g = out.createGraphics();
          g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
          g.setRenderingHint(
              RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
          float H = 1000f * height / width, top = .28f * H;
          g.setColor(Color.WHITE);
          g.fillRect(0, 0, width, height);
          g.scale(width / 1000., width / 1000.);
          g.setColor(new Color(0xededed));
          g.fill(new Rectangle2D.Float(0, top, 1000, H));
          float scale =
              i == 0
                  ? Math.min(1000f / 768, (.635f * H - top) / (.84f * 1152))
                  : Math.max(1000f / 768, (H - top) / 1152);
          g.drawImage(
              source, new AffineTransform(scale, 0, 0, scale, (1000 - 768 * scale) / 2, top), null);
          g.translate(0, H * .635f);
          g.setColor(new Color(0xe6ffffff, true));
          g.fill(new RoundRectangle2D.Float(45, 0, 910, H * .205f, 60, 60));
          g.scale(1, H / 2100);
          g.setColor(Color.BLACK);
          line(g, a[0] + "  " + a[1] + "   " + a[2], 85, 74, true);
          line(
              g,
              a[3] + "    " + a[4] + "  /  " + new String[] {"アメ", "イヌ", "ウミ"}[i] + "    " + a[5],
              165,
              54,
              false);
          line(g, a[6], 224, 43, false);
          g.drawLine(95, 250, 905, 250);
          line(g, a[7], 322, 49, false);
          line(g, a[8], 388, 43, false);
          g.dispose();
          for (int y = 0; y < height * .28 - 2; y++)
            for (int x = 0; x < width; x++) assert out.getRGB(x, y) == -1;
          ImageIO.write(out, "jpg", new File(dir, Club.NAMES[r] + "-" + a[3] + ".jpg"));
          if (i == r) p.drawImage(out, 15 + r * 310, 20, 290, height * 290 / width, null);
        }
      p.dispose();
      ImageIO.write(proof, "jpg", new File("out/preview-" + width + ".jpg"));
    }
  }
}
