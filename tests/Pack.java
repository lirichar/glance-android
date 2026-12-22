package ink.glance.study;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import javax.imageio.*;
import javax.imageio.stream.ImageOutputStream;

// Keep the original MOSS PNG files on the workstation. Package full-resolution JPEGs on mobile.
class Pack {
  public static void main(String[] args) throws Exception {
    Path source = Paths.get("out", "moss");
    int count = 0;
    for (int i = 3; i < Club.COUNT; i++)
      for (int r = 0; r < 3; r++) {
        String key = "study-" + r + "-" + i;
        Path png = source.resolve(key + ".png"), jpg = Paths.get("assets", key + ".jpg");
        if (!Files.isRegularFile(png)) {
          if (args.length == 0) throw new IOException("Missing " + png);
          continue;
        }
        count++;
        if (Files.isRegularFile(jpg)
            && Files.getLastModifiedTime(jpg).compareTo(Files.getLastModifiedTime(png)) >= 0)
          continue;
        BufferedImage image = ImageIO.read(png.toFile());
        if (image == null || image.getWidth() != 832 || image.getHeight() != 1248)
          throw new IOException("Bad file " + png);
        ImageWriter w = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam param = w.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(.94f);
        Path tmp = source.resolve(key + ".part.jpg");
        try (ImageOutputStream out = ImageIO.createImageOutputStream(tmp.toFile())) {
          w.setOutput(out);
          w.write(null, new IIOImage(image, null, null), param);
        } finally {
          w.dispose();
          image.flush();
        }
        Files.move(tmp, jpg, StandardCopyOption.REPLACE_EXISTING);
      }
    System.out.println("Mobile JPEGs ready: " + count + " / " + (3 * Club.COUNT - 9));
  }
}
