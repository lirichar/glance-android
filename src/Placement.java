package ink.glance.study;

// Coordinates match Caption's 1000 x 2100 reference page.
final class Placement {
  static final int CLOCK = 1, TEXT = 2, NONE = 0;
  static final int BASE = 1762, HEIGHT = 2100;
  int top, shift;

  Placement(int top, int shift) {
    this.top = clamp(top, 16, 43);
    this.shift = clamp(shift, minShift(), 0);
  }

  static int clamp(int v, int low, int high) {
    return Math.min(high, Math.max(low, v));
  }

  // Keep room for the longest caption (382), its fade (126) and a small gap.
  int minShift() {
    return top * 21 + 382 + 126 + 24 - BASE;
  }

  int hit(float y, int height, float tolerance) {
    if (Math.abs(y - top * 21) <= tolerance) return CLOCK;
    if (y >= BASE + shift - height - tolerance * .3f && y <= BASE + shift + tolerance * .3f)
      return TEXT;
    return NONE;
  }

  Placement drag(int target, float delta) {
    if (target == CLOCK) return new Placement(top + Math.round(delta / 21f), shift);
    if (target == TEXT) return new Placement(top, shift + Math.round(delta));
    return this;
  }
}
