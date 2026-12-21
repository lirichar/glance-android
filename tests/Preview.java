package ink.glance.study;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.*;
import java.nio.file.*;
import javax.imageio.ImageIO;

class Preview {
  public static void main(String[] args) throws Exception {
    var words = Files.readAllLines(Paths.get("assets/course.txt"));
    for (int style = 0; style < 2; style++)
      for (int width : new int[] {1080, 1440}) {
        int height = width == 1080 ? 2340 : 3088;
        File dir = new File("out/layouts/" + style + "/" + (width == 1080 ? "S23" : "S23-Ultra"));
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
                i == 0 && r != 0
                    ? Math.min(
                        1000f / source.getWidth(), (.635f * H - top) / (.84f * source.getHeight()))
                    : Math.max(1000f / source.getWidth(), (H - top) / source.getHeight());
            g.drawImage(
                source,
                new AffineTransform(
                    scale, 0, 0, scale, (1000 - source.getWidth() * scale) / 2, top),
                null);
            g.scale(1, H / 2100);
            Caption.paint(
                new Caption.Surface() {
                  public void fade(int start, int end) {
                    g.setPaint(
                        new GradientPaint(
                            0,
                            start,
                            new Color(0x00ffffff, true),
                            0,
                            end,
                            new Color(0xf2ffffff, true)));
                    g.fillRect(0, start, 1000, 2100 - start);
                  }

                  public void panel(int x, int y, int w, int h) {
                    g.setColor(new Color(0xeaffffff, true));
                    g.fillRoundRect(x, y, w, h, 48, 48);
                  }

                  public void rule(int x, int y, int x2, int y2) {
                    g.setColor(new Color(0x55000000, true));
                    g.setStroke(new BasicStroke(2));
                    g.drawLine(x, y, x2, y2);
                  }

                  public void label(
                      String value,
                      int x,
                      int baseline,
                      int w,
                      int size,
                      boolean bold,
                      boolean center,
                      int color) {
                    g.setColor(new Color(color, true));
                    Font f = new Font("Microsoft YaHei", bold ? Font.BOLD : Font.PLAIN, size);
                    int px = g.getFontMetrics(f).stringWidth(value);
                    if (px > w) f = f.deriveFont(size * w / (float) px);
                    g.setFont(f);
                    g.drawString(
                        value,
                        center ? x + (w - g.getFontMetrics().stringWidth(value)) / 2 : x,
                        baseline);
                  }
                },
                a,
                new String[] {"アメ", "イヌ", "ウミ"}[i],
                style == 1,
                0);
            g.dispose();
            for (int y = 0; y < height * .28 - 2; y++)
              for (int x = 0; x < width; x++) assert out.getRGB(x, y) == -1;
            ImageIO.write(out, "png", new File(dir, Club.NAMES[r] + "-" + a[3] + ".png"));
            if (i == r) p.drawImage(out, 15 + r * 310, 20, 290, height * 290 / width, null);
          }
        p.dispose();
        ImageIO.write(proof, "jpg", new File("out/preview-" + style + "-" + width + ".jpg"));
      }
  }
}
