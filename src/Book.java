package ink.glance.study;

import android.app.*;
import android.content.*;
import android.graphics.*;
import java.io.*;
import java.time.LocalDate;
import java.util.*;

class Book {
  final Context c;
  final SharedPreferences p;
  final List<String[]> words = new ArrayList<>();

  Book(Context ctx) {
    c = ctx.getApplicationContext();
    p = c.getSharedPreferences("book", 0);
    try (BufferedReader in =
        new BufferedReader(new InputStreamReader(c.getAssets().open("course.txt"), "UTF-8"))) {
      String line;
      while ((line = in.readLine()) != null) words.add(line.split(" "));
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  String get(String k, String d) {
    return p.getString(k, d);
  }

  void set(String k, String v) {
    p.edit().putString(k, v).apply();
  }

  int num(String k, int d) {
    return p.getInt(k, d);
  }

  void put(String k, int v) {
    p.edit().putInt(k, v).apply();
  }

  String id(int i) {
    return words.get(i)[0];
  }

  String[] word(int i) {
    String[] a = words.get(i).clone();
    a[7] = get("jp" + id(i), a[7]);
    a[8] = get("cn" + id(i), a[8]);
    return a;
  }

  String kana(int i) {
    StringBuilder s = new StringBuilder();
    for (char ch : words.get(i)[4].toCharArray()) s.append((char) (ch + 96));
    return s.toString();
  }

  String day() {
    return LocalDate.now().toString();
  }

  int level(int i) {
    return num("score" + id(i), 0);
  }

  List<Integer> range(String key) {
    String s = get(key, "あいうえお");
    List<Integer> result = new ArrayList<>();
    for (int i = 0; i < words.size(); i++) if (s.contains(id(i))) result.add(i);
    return result;
  }

  int choose() {
    int[] weights = new int[words.size()];
    for (int i = 0; i < weights.length; i++)
      weights[i] = Learning.weight(num("seen" + id(i), 0), level(i));
    return Learning.pick(range("active"), num("last", -1), weights, new Random());
  }

  File file(String name) {
    return new File(c.getFilesDir(), name);
  }

  static Bitmap decode(File f) throws IOException {
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    BitmapFactory.decodeFile(f.getPath(), o);
    if (o.outWidth < 1) throw new IOException("无法识别图片");
    o.inJustDecodeBounds = false;
    o.inSampleSize = 1;
    while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 2400) o.inSampleSize *= 2;
    Bitmap b = BitmapFactory.decodeFile(f.getPath(), o);
    if (b == null) throw new IOException("图片解码失败");
    return b;
  }

  String art(int i) {
    return get("art" + id(i), i == 0 ? "rain" : "");
  }

  Bitmap image(int i) throws IOException {
    String name = art(i);
    if (name.isEmpty()) return null;
    if (name.equals("rain"))
      try (InputStream in = c.getAssets().open("rain.png")) {
        return BitmapFactory.decodeStream(in);
      }
    return decode(file(name));
  }

  static void line(Canvas g, Paint t, String s, float x, float y, float size, float max) {
    t.setTextSize(size);
    float w = t.measureText(s);
    if (w > max) t.setTextSize(size * max / w);
    g.drawText(s, x, y, t);
  }

  Bitmap render(int i, int width) {
    android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
    int h =
        (int)
            (width
                * Math.max(
                    1.75f,
                    (float) Math.max(dm.heightPixels, dm.widthPixels)
                        / Math.min(dm.heightPixels, dm.widthPixels)));
    Bitmap out = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888);
    Canvas g = new Canvas(out);
    g.scale(width / 1000f, width / 1000f);
    float H = 1000f * h / width, top = H * num("top", 28) / 100;
    g.drawColor(num("dark", 0) == 1 ? Color.BLACK : Color.WHITE);
    Paint t = new Paint(3);
    t.setColor(0xffededed);
    g.drawRect(0, top, 1000, H, t);
    String[] a = word(i);
    Bitmap b = null;
    try {
      b = image(i);
    } catch (IOException ignored) {
    }
    if (b != null) {
      float scale = Math.max(1000f / b.getWidth(), (H - top) / b.getHeight());
      g.save();
      g.clipRect(0, top, 1000, H);
      float x = (1000 - b.getWidth() * scale) / 2;
      g.drawBitmap(
          b, null, new RectF(x, top, x + b.getWidth() * scale, top + b.getHeight() * scale), t);
      g.restore();
      b.recycle();
    } else {
      t.setColor(0xffdcdcdc);
      for (int k = 1; k < 36; k++) g.drawLine(0, top + 50 * k, 1000, top + 50 * k, t);
      t.setColor(0xff181818);
      t.setTextAlign(Paint.Align.CENTER);
      float gap = .59f * H - top;
      line(g, t, a[0], 500, top + gap * .78f, gap * .77f, 800);
      t.setTextAlign(Paint.Align.LEFT);
    }
    float y = H * .59f;
    t.setColor(0xe6ffffff);
    g.drawRoundRect(45, y, 955, y + H * .25f, 30, 30, t);
    g.save();
    g.translate(95, y);
    g.scale(1, H / 2100);
    t.setColor(Color.BLACK);
    t.setFakeBoldText(true);
    line(g, t, a[0] + "  " + a[1] + "   " + a[2], 0, 112, 90, 810);
    t.setFakeBoldText(false);
    line(g, t, a[3] + "    " + a[4] + "  /  " + kana(i) + "    " + a[5], 0, 214, 58, 810);
    line(g, t, a[6], 0, 282, 46, 810);
    g.drawLine(0, 316, 810, 316, t);
    line(g, t, a[7], 0, 395, 51, 810);
    line(g, t, a[8], 0, 467, 43, 810);
    g.restore();
    return out;
  }

  static synchronized void apply(Book book, int i) throws IOException {
    Bitmap b = book.render(i, 1080);
    try {
      if (WallpaperManager.getInstance(book.c).setBitmap(b, null, false, WallpaperManager.FLAG_LOCK)
          == 0) throw new IOException("系统未接受壁纸");
      book.put("last", i);
      book.set("error", "");
    } finally {
      b.recycle();
    }
  }
}

