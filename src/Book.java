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

  final Course course;
  final String courseId, allKeys;
  final int[] directions;
  static final int[] WORD_MODES = {2, 9};

  Book(Context ctx) {
    this(ctx, ctx.getSharedPreferences("book", 0).getString("studying", Course.KANA));
  }

  Book(Context ctx, String name) {
    c = ctx.getApplicationContext();
    p = c.getSharedPreferences("book", 0);
    course = Course.load(c, name);
    courseId = course == null ? Course.KANA : course.id;
    allKeys = course == null ? "あいうえお" : String.join(",", course.ids);
    directions = course == null ? Memory.MODES : WORD_MODES;
    if (course != null) {
      words.addAll(course.words);
      return;
    }
    try (BufferedReader in =
        new BufferedReader(new InputStreamReader(c.getAssets().open("course.txt"), "UTF-8"))) {
      String line;
      while ((line = in.readLine()) != null) words.add(line.split(" "));
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  boolean vocab() {
    return course != null;
  }

  String title() {
    return vocab() ? course.title : "五十音";
  }

  String tag(int i) {
    return vocab() ? word(i)[3] : id(i);
  }

  String language() {
    return vocab() ? course.language : "ja-JP";
  }

  String direction(int m) {
    return vocab() ? (m == 2 ? "看词选义" : "看义选词") : Memory.LABEL[m];
  }

  String key(String k) {
    switch (k) {
      case "scope":
      case "active":
      case "last":
      case "smartWalls":
      case "new":
      case "review":
      case "pendingNew":
      case "pendingReview":
      case "studyHints":
        return Course.field(courseId, k);
      default:
        return k;
    }
  }

  String all() {
    return allKeys;
  }

  boolean pinned() {
    return courseId.equals(p.getString("wallCourse", Course.KANA));
  }

  Book wallBook() {
    return pinned() ? this : new Book(c, p.getString("wallCourse", Course.KANA));
  }

  String sample(String role, int i) {
    int n = vocab() ? course.pictures.get(i) : i;
    return n < 0 ? "" : Club.sample(role, n);
  }

  String reading(int i) {
    String[] a = word(i);
    return vocab() ? a[4] : a[4] + "   /   " + kana(i) + "   /   " + a[5];
  }

  String get(String k, String d) {
    if (vocab() && k.equals("scope")) d = all();
    return p.getString(key(k), d);
  }

  void set(String k, String v) {
    p.edit().putString(key(k), v).apply();
  }

  int num(String k, int d) {
    return p.getInt(key(k), d);
  }

  void put(String k, int v) {
    p.edit().putInt(key(k), v).apply();
  }

  String id(int i) {
    return vocab() ? course.ids.get(i) : words.get(i)[0];
  }

  String[] word(int i) {
    String[] a = words.get(i).clone();
    a[7] = get("jp" + id(i), a[7]);
    a[8] = get("cn" + id(i), a[8]);
    return a;
  }

  String kana(int i) {
    if (vocab()) return "";
    StringBuilder s = new StringBuilder();
    for (char ch : words.get(i)[4].toCharArray()) s.append((char) (ch + 96));
    return s.toString();
  }

  String day() {
    return LocalDate.now().toString();
  }

  int today() {
    return (int) LocalDate.now().toEpochDay();
  }

  Memory card(int i, int m) {
    return Memory.read(get("fs" + m + id(i), ""));
  }

  int level(int i) {
    int hits = 0;
    for (int m : directions) hits += card(i, m).passed;
    return hits * 100 / (directions.length * 2);
  }

  int solid(int i) {
    int count = 0;
    for (int m : directions) if (card(i, m).passed == 2) count++;
    return count;
  }

  int due(int i) {
    int day = Integer.MAX_VALUE;
    for (int m : directions) day = Math.min(day, card(i, m).due);
    return day;
  }

  int weakness(int i) {
    if (num("seen" + id(i), 0) == 0) return 5;
    int weight = Learning.weight(1, level(i));
    int day = today();
    for (int m : directions) {
      Memory c = card(i, m);
      if (c.retry > 0) return 15;
      if (c.last > 0 && day >= c.due)
        weight = Math.max(weight, 5 + (int) (8 * (1 - c.recall(day))));
    }
    return weight;
  }

  Memory[] skills(int i) {
    Memory[] cards = new Memory[Memory.LABEL.length];
    for (int m : directions) cards[m] = card(i, m);
    return cards;
  }

  int nextSkill(int i, boolean errors) {
    if (vocab()) {
      Memory left = card(i, 2), right = card(i, 9);
      int day = today();
      boolean a = left.retry > 0 && (errors || left.due <= day),
          d = right.retry > 0 && (errors || right.due <= day);
      if (a != d) return a ? 2 : 9;
      return left.due <= right.due ? 2 : 9;
    }
    return ReviewPlan.skill(skills(i), num("seen" + id(i), 0), today(), -1, errors);
  }

  int retries(int i) {
    int count = 0;
    for (int m : directions) count += card(i, m).retry;
    return count;
  }

  List<Integer> range(String key) {
    String s = get(key, all());
    if (vocab()) {
      Set<String> keys = new HashSet<>(Arrays.asList(s.split(",")));
      List<Integer> range = new ArrayList<>();
      for (int i = 0; i < words.size(); i++) if (keys.contains(id(i))) range.add(i);
      if (range.isEmpty()) range.add(0);
      return range;
    }
    List<Integer> result = new ArrayList<>();
    for (int i = 0; i < words.size(); i++) if (s.contains(id(i))) result.add(i);
    return result;
  }

  List<Integer> wallpaperRange(String manual) {
    int source = num("smartWalls", WallPicks.OFF);
    if (source != WallPicks.OFF) {
      List<Integer> recommended = new WallPicks(this, source).ids;
      if (!recommended.isEmpty()) return recommended;
    }
    return range(manual);
  }

  int choose(List<Integer> options) {
    int[] weights = new int[words.size()];
    for (int i : options) weights[i] = weakness(i);
    return Learning.pick(options, num("last", -1), weights, new Random());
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

  String role() {
    return get("role", Club.NAMES[0]);
  }

  String artKey(String role, int i) {
    return "image:" + role + ":" + id(i);
  }

  String art(int i) {
    String role = role();
    return get(artKey(role, i), get("art" + id(i), sample(role, i)));
  }

  boolean bundled(String name) {
    return name.equals("rain") || name.startsWith("study-");
  }

  InputStream openArt(String name) throws IOException {
    if (bundled(name)) return c.getAssets().open(name.equals("rain") ? "rain.png" : name);
    return new FileInputStream(file(name));
  }

  int sessions(String role) {
    return num("sessions:" + role, 0);
  }

  void installClub() {
    if (num("clubVersion", 0) >= 1) return;
    try (BufferedReader reader =
        new BufferedReader(new InputStreamReader(c.getAssets().open("club.json"), "UTF-8"))) {
      StringBuilder data = new StringBuilder();
      String line;
      while ((line = reader.readLine()) != null) data.append(line);
      org.json.JSONArray roles = new org.json.JSONArray(data.toString());
      SharedPreferences.Editor ed = p.edit();
      for (int r = 0; r < roles.length(); r++) {
        org.json.JSONObject o = roles.getJSONObject(r);
        String k = "prompt" + o.getString("name");
        if (!p.contains(k))
          ed.putString(
              k,
              o.getString("prompt")
                  + "\n"
                  + o.getString("style")
                  + "\n"
                  + o.getString("sceneTemplate")
                  + "\nAvoid: "
                  + o.getString("negative"));
      }
      ed.putInt("clubVersion", 1).apply();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  Bitmap image(int i) throws IOException {
    String name = art(i);
    if (name.isEmpty()) return null;
    if (bundled(name))
      try (InputStream in = openArt(name)) {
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

  String layoutKey(int i) {
    return Placement.key(role(), id(i), art(i));
  }

  Placement placement(String key) {
    Placement old =
        new Placement(num("top", 28), num("shift", 0)).theme(num("caption", 1), num("dark", 0));
    return Placement.read(get(key, ""), old);
  }

  Placement placement(int i) {
    return placement(layoutKey(i));
  }

  void savePlacement(String key, Placement value) {
    set(key, value.encode());
  }

  void savePlacement(int i, Placement value) {
    savePlacement(layoutKey(i), value);
  }

  float aspect() {
    android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
    return Math.max(
        1.75f,
        (float) Math.max(dm.heightPixels, dm.widthPixels)
            / Math.min(dm.heightPixels, dm.widthPixels));
  }

  Bitmap render(int i, int width) {
    int h = Math.round(width * aspect());
    Bitmap out = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888);
    Placement layout = placement(i);
    Bitmap image = null;
    try {
      image = image(i);
    } catch (IOException ignored) {
    }
    try {
      draw(new Canvas(out), width, h, i, image, layout);
    } finally {
      if (image != null) image.recycle();
    }
    return out;
  }

  static float[] imageSize(Bitmap image, Placement p, float height) {
    float scale =
        Math.max(1000f / image.getWidth(), (height * (1 - p.top / 100f)) / image.getHeight())
            * p.zoom;
    return new float[] {image.getWidth() * scale, image.getHeight() * scale * 2100f / height};
  }

  int captionMode(int i) {
    int setting = num("studyHints", Caption.FULL);
    if (setting != Caption.AUTO) return setting;
    int count = 0;
    for (int m : directions) {
      Memory current = card(i, m);
      if (current.retry > 0) return Caption.FULL;
      if (current.passed == 2) count++;
    }
    return count == directions.length
        ? Caption.SCENE
        : count >= directions.length / 2 ? Caption.JAPANESE : Caption.FULL;
  }

  int captionHeight(int i, boolean hasArt) {
    int hint = hasArt ? captionMode(i) : Caption.FULL;
    return hint == Caption.SCENE
        ? 0
        : vocab() ? 320 : hint == Caption.JAPANESE ? 250 : Caption.height(word(i));
  }

  void draw(Canvas g, float width, float h, int i, Bitmap b, Placement layout) {
    g.save();
    g.scale(width / 1000f, width / 1000f);
    float H = 1000f * h / width, top = H * layout.top / 100;
    g.drawColor(layout.dark == 1 ? Color.BLACK : Color.WHITE);
    Paint t = new Paint(3);
    t.setColor(b == null ? 0xffededed : layout.dark == 1 ? Color.BLACK : Color.WHITE);
    g.drawRect(0, top, 1000, H, t);
    String[] a = word(i);

    if (b != null) {
      float[] wh = imageSize(b, layout, H);
      Placement fit = layout.bounded(wh[0], wh[1]);
      g.save();
      g.clipRect(0, top, 1000, H);
      float x = (1000 - wh[0]) / 2 + fit.x, y = top + fit.y * H / 2100f;
      g.drawBitmap(b, null, new RectF(x, y, x + wh[0], y + wh[1] * H / 2100f), t);
      g.restore();
    } else {
      t.setColor(0xffdcdcdc);
      for (int k = 1; k < 36; k++) g.drawLine(0, top + 50 * k, 1000, top + 50 * k, t);
      t.setColor(0xff181818);
      t.setTextAlign(Paint.Align.CENTER);
      float gap =
          Math.min(
                      .59f,
                      (1762 + layout.shift - (captionHeight(i, false) + 120) * layout.size) / 2100f)
                  * H
              - top;
      if (gap < 80) gap = H * .59f - top;
      line(g, t, a[0], 500, top + gap * .78f, gap * .77f, 800);
      t.setTextAlign(Paint.Align.LEFT);
    }
    g.save();
    g.scale(1, H / 2100);
    float sx = layout.widthScale(), sy = layout.size;
    int bottom = Placement.BASE + layout.shift;
    g.translate(500 + layout.offset, bottom);
    g.scale(sx, sy);
    g.translate(-500, -bottom);
    Caption.paintStudy(
        new Caption.Surface() {
          public void fade(int start, int end) {
            t.setShader(
                new LinearGradient(
                    0, start, 0, end, 0x00ffffff, 0xf2ffffff, Shader.TileMode.CLAMP));
            g.drawRect(-2000, start, 3000, layout.shift < 0 ? bottom + 24 : 5000, t);
            t.setShader(null);
          }

          public void panel(int x, int y, int w, int h) {
            t.setColor(0xeaffffff);
            g.drawRoundRect(x, y, x + w, y + h, 24, 24, t);
          }

          public void rule(int x, int y, int x2, int y2) {
            t.setColor(0x55000000);
            t.setStrokeWidth(2);
            g.drawLine(x, y, x2, y2, t);
          }

          public void label(
              String value,
              int x,
              int baseline,
              int width,
              int size,
              boolean bold,
              boolean center,
              int color) {
            t.setColor(color);
            t.setFakeBoldText(bold);
            t.setTextAlign(center ? Paint.Align.CENTER : Paint.Align.LEFT);
            float anchor = center ? x + width / 2 : x;
            g.save();
            g.translate(anchor, baseline);
            g.scale(sy / sx, 1);
            line(g, t, value, 0, 0, size, width * sx / sy);
            g.restore();
          }
        },
        a,
        vocab() ? null : kana(i),
        layout.style == 1,
        layout.shift,
        b == null ? Caption.FULL : captionMode(i));
    g.restore();
    g.restore();
  }

  byte[] prepare(int i) throws IOException {
    Bitmap bitmap = render(i, 1080);
    try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)) throw new IOException("编码失败");
      return out.toByteArray();
    } finally {
      bitmap.recycle();
    }
  }

  String signature(int i) {
    int hint = captionMode(i);
    return layoutKey(i)
        + "|"
        + placement(i).encode()
        + "|"
        + Arrays.toString(word(i))
        + "|"
        + aspect()
        + (hint == Caption.FULL ? "" : "|" + hint);
  }

  static synchronized void apply(Book book, int i) throws IOException {
    Bitmap b = book.render(i, 1080);
    try {
      if (WallpaperManager.getInstance(book.c).setBitmap(b, null, false, WallpaperManager.FLAG_LOCK)
          == 0) throw new IOException("系统未接受壁纸");
      book.put("last", i);
      Scenes.mark(book, i, "lock");
      book.set("error", "");
    } finally {
      b.recycle();
    }
  }
}
