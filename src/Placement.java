package ink.glance.study;

// Geometry is stored in a 1000 x 2100 page, independent of preview resolution.
final class Placement {
  static final int CLOCK = 1, TEXT = 2, IMAGE = 3, NONE = 0;
  static final int BASE = 1762, HEIGHT = 2100;
  final int top, shift, style, dark;
  final float zoom, x, y, size, offset;

  Placement(int top, int shift) {
    this(top, shift, 1, 0, 1, 0, 0, 1, 0);
  }

  Placement(
      int top,
      int shift,
      int style,
      int dark,
      float zoom,
      float x,
      float y,
      float size,
      float offset) {
    this.top = Math.max(16, Math.min(43, top));
    this.style = style == 0 ? 0 : 1;
    this.dark = dark == 0 ? 0 : 1;
    this.zoom = limit(zoom, .45f, 4f);
    this.size = limit(size, .55f, 1.45f);
    this.x = limit(x, -50000, 50000);
    this.y = limit(y, -50000, 50000);
    float room = 500 - 465 * widthScale();
    this.offset = limit(offset, -room, room);
    this.shift = Math.min(0, Math.max(minShift(), shift));
  }

  static float limit(float v, float lo, float hi) {
    if (!Float.isFinite(v)) throw new IllegalArgumentException();
    return Math.max(lo, Math.min(hi, v));
  }

  float widthScale() {
    return Math.min(1.04f, size);
  }

  int minShift() {
    return top * 21 + Math.round(508 * size) + 24 - BASE;
  }

  int hit(float y, int height, float tolerance) {
    return hit(500, y, height, tolerance);
  }

  int hit(float px, float py, int height, float tolerance) {
    if (Math.abs(py - top * 21) <= tolerance) return CLOCK;
    if (Math.abs(px - 500 - offset) < 480 * widthScale() + 10
        && py >= BASE + shift - height * size - tolerance * .3f
        && py <= BASE + shift + tolerance * .3f) return TEXT;
    return NONE;
  }

  Placement theme(int style, int dark) {
    return new Placement(top, shift, style, dark, zoom, x, y, size, offset);
  }

  Placement drag(int part, float delta) {
    return change(part, 0, delta, 1, 500, BASE + shift);
  }

  Placement change(int part, float dx, float dy, float factor, float fx, float fy) {
    if (part == CLOCK)
      return new Placement(
          top + Math.round(dy / 21f), shift, style, dark, zoom, x, y, size, offset);
    if (part == TEXT) {
      float s = limit(size * factor, .55f, 1.45f);
      float ox = offset + dx + (500 + offset - fx) * (Math.min(1.04f, s) / widthScale() - 1);
      int ny = Math.round(shift + dy + (BASE + shift - fy) * (s / size - 1));
      return new Placement(top, ny, style, dark, zoom, x, y, s, ox);
    }
    if (part == IMAGE) {
      float z = limit(zoom * factor, .45f, 4f);
      float nx = x + dx + (500 + x - fx) * (z / zoom - 1);
      float ny = y + dy + (top * 21 + y - fy) * (z / zoom - 1);
      return new Placement(top, shift, style, dark, z, nx, ny, size, offset);
    }
    return this;
  }

  // The reference point is the top centre of the image. Keep a visible strip even at minimum zoom.
  Placement bounded(float w, float h) {
    float visibleX = Math.min(160, w * .45f), visibleY = Math.min(240, h * .45f);
    return new Placement(
        top,
        shift,
        style,
        dark,
        zoom,
        limit(x, -500 - w / 2 + visibleX, 500 + w / 2 - visibleX),
        limit(y, visibleY - h, HEIGHT - top * 21 - visibleY),
        size,
        offset);
  }

  static String key(String role, String kana, String art) {
    return "layout2:" + role.length() + ":" + role + ":" + kana + ":" + art;
  }

  String encode() {
    return top + "," + shift + "," + style + "," + dark + "," + zoom + "," + x + "," + y + ","
        + size + "," + offset;
  }

  static Placement read(String data, Placement fallback) {
    if (data.isEmpty()) return fallback;
    String[] a = data.split(",");
    if (a.length != 9) return fallback;
    try {
      return new Placement(
          Integer.parseInt(a[0]),
          Integer.parseInt(a[1]),
          Integer.parseInt(a[2]),
          Integer.parseInt(a[3]),
          Float.parseFloat(a[4]),
          Float.parseFloat(a[5]),
          Float.parseFloat(a[6]),
          Float.parseFloat(a[7]),
          Float.parseFloat(a[8]));
    } catch (IllegalArgumentException e) {
      return fallback;
    }
  }
}
