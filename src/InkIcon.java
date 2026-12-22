package ink.glance.study;

import android.graphics.*;
import android.graphics.drawable.Drawable;

// Small line drawings in a 24 dp square, matching the notebook navigation.
final class InkIcon extends Drawable {
  final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  final int kind;

  InkIcon(int kind, int color, int side, boolean strong) {
    this.kind = kind;
    setBounds(0, 0, side, side);
    p.setColor(color);
    p.setStrokeWidth(strong ? 2.25f : 1.6f);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStyle(Paint.Style.STROKE);
  }

  void stroke(Canvas c, float... xy) {
    Path a = new Path();
    a.moveTo(xy[0], xy[1]);
    for (int i = 2; i < xy.length; i += 2) a.lineTo(xy[i], xy[i + 1]);
    c.drawPath(a, p);
  }

  public void draw(Canvas c) {
    Rect b = getBounds();
    c.save();
    c.translate(b.left, b.top);
    c.scale(b.width() / 24f, b.height() / 24f);
    switch (kind) {
      case 0:
        c.drawRoundRect(4, 4, 20, 21, 3, 3, p);
        stroke(c, 8, 2, 8, 6);
        stroke(c, 16, 2, 16, 6);
        stroke(c, 4, 9, 20, 9);
        stroke(c, 9, 14, 11, 16, 15, 12);
        break;
      case 1:
        stroke(c, 4, 16, 17, 3, 21, 7, 8, 20, 3, 21, 4, 16);
        stroke(c, 14, 6, 18, 10);
        stroke(c, 13, 20, 21, 20);
        break;
      case 2:
        c.drawRoundRect(3, 3, 21, 21, 4, 4, p);
        c.drawCircle(9, 9, 2, p);
        stroke(c, 4, 18, 9, 13, 12, 16, 17, 11, 21, 15);
        break;
      case 3:
        stroke(
            c, 12, 6, 7, 4, 2, 4, 2, 19, 7, 19, 12, 21, 17, 19, 22, 19, 22, 4, 17, 4, 12, 6, 12,
            21);
        break;
      case 4:
        c.drawCircle(12, 7, 4, p);
        c.drawArc(4, 14, 20, 28, 180, 180, false, p);
        break;
      case 5:
        stroke(c, 9, 6, 15, 12, 9, 18);
        break;
      case 6:
        stroke(c, 3, 9, 7, 9, 12, 4, 12, 20, 7, 15, 3, 15, 3, 9);
        c.drawArc(9, 7, 19, 17, -50, 100, false, p);
        c.drawArc(6, 4, 22, 20, -48, 96, false, p);
        break;
      case 7:
        stroke(c, 4, 19, 4, 12);
        stroke(c, 11, 19, 11, 5);
        stroke(c, 18, 19, 18, 9);
        break;
      case 8:
        stroke(c, 5, 3, 19, 3, 19, 21, 12, 16, 5, 21, 5, 3);
        break;
      case 9:
        stroke(c, 3, 9, 3, 15);
        stroke(c, 7, 6, 7, 18);
        stroke(c, 12, 3, 12, 21);
        stroke(c, 17, 7, 17, 17);
        stroke(c, 21, 10, 21, 14);
        break;
      case 10:
        stroke(c, 4, 9, 4, 5, 8, 5);
        stroke(c, 16, 5, 20, 5, 20, 9);
        stroke(c, 4, 15, 4, 19, 8, 19);
        stroke(c, 16, 19, 20, 19, 20, 15);
        break;
      case 11:
        c.drawCircle(12, 12, 9, p);
        stroke(c, 12, 7, 12, 12, 16, 14);
        break;
      case 12:
        stroke(c, 15, 6, 9, 12, 15, 18);
        break;
    }
    c.restore();
  }

  public void setAlpha(int a) {
    p.setAlpha(a);
  }

  public void setColorFilter(ColorFilter f) {
    p.setColorFilter(f);
  }

  public int getOpacity() {
    return PixelFormat.TRANSLUCENT;
  }
}
