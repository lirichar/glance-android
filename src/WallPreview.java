package ink.glance.study;

import android.graphics.*;
import android.view.*;
import java.util.function.IntConsumer;

final class WallPreview extends View {
  final Book book;
  final boolean full;
  final Runnable changed;
  final IntConsumer next;
  final RectF bounds = new RectF();
  final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
  final int slop;
  final float density;
  Bitmap art;
  int index;
  boolean ready;
  Placement start, live;
  float downX, downY;
  int target;
  boolean moved, swipe;

  WallPreview(Main host, boolean fullscreen, Runnable changed, IntConsumer next) {
    super(host);
    book = host.b;
    full = fullscreen;
    this.changed = changed;
    this.next = next;
    slop = ViewConfiguration.get(host).getScaledTouchSlop();
    density = getResources().getDisplayMetrics().density;
    setContentDescription(full ? "拖动文字或时钟边界，轻点返回" : "拖动文字或时钟边界，轻点放大，横滑换图");
    setBackgroundColor(full ? Color.BLACK : Color.WHITE);
  }

  void show(int i, Bitmap image) {
    index = i;
    art = image;
    ready = true;
    invalidate();
  }

  protected void onSizeChanged(int w, int h, int oldW, int oldH) {
    float inset = full ? 0 : density, ratio = book.aspect();
    float width = Math.min(w - inset * 2, (h - inset * 2) / ratio), height = width * ratio;
    bounds.set((w - width) / 2, (h - height) / 2, (w + width) / 2, (h + height) / 2);
  }

  protected void onDraw(Canvas g) {
    if (!ready || bounds.isEmpty()) return;
    Placement p = live == null ? book.placement() : live;
    g.save();
    g.clipRect(bounds);
    g.translate(bounds.left, bounds.top);
    book.draw(g, bounds.width(), bounds.height(), index, art, p);
    g.restore();
    if (!full) {
      pen.setColor(0xffdcdcdc);
      pen.setStyle(Paint.Style.STROKE);
      pen.setStrokeWidth(density);
      g.drawRect(bounds, pen);
      pen.setStyle(Paint.Style.FILL);
    }
    if (!full || live != null) {
      float y = bounds.top + bounds.height() * p.top / 100f;
      float x = bounds.centerX();
      pen.setColor(0xdfffffff);
      g.drawRoundRect(
          x - 20 * density,
          y - 5 * density,
          x + 20 * density,
          y + 5 * density,
          5 * density,
          5 * density,
          pen);
      pen.setColor(0xff282828);
      g.drawRoundRect(
          x - 13 * density, y - density, x + 13 * density, y + density, density, density, pen);
    }
    if (live != null) {
      float y = bounds.top + bounds.height() * .84f;
      pen.setColor(0xbbffffff);
      g.drawRect(bounds.left, y - density, bounds.right, y + density, pen);
      pen.setColor(0x99000000);
      g.drawLine(bounds.left, y, bounds.right, y, pen);
    }
  }

  float units(float pixels) {
    return pixels * Placement.HEIGHT / bounds.height();
  }

  public boolean onTouchEvent(MotionEvent e) {
    if (!ready || bounds.isEmpty()) return false;
    float dx = e.getX() - downX, dy = e.getY() - downY;
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        downX = e.getX();
        downY = e.getY();
        start = book.placement();
        moved = swipe = false;
        live = null;
        target =
            start.hit(
                units(downY - bounds.top), Caption.height(book.word(index)), units(18 * density));
        if (target != Placement.NONE) getParent().requestDisallowInterceptTouchEvent(true);
        return true;
      case MotionEvent.ACTION_MOVE:
        if (start == null) return true;
        if (!moved && Math.max(Math.abs(dx), Math.abs(dy)) > slop) {
          moved = true;
          swipe = next != null && !full && Math.abs(dx) > Math.abs(dy) * 1.35f;
          if (swipe) getParent().requestDisallowInterceptTouchEvent(true);
          else if (target != Placement.NONE)
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        }
        if (moved && !swipe && target != Placement.NONE) {
          live = start.drag(target, units(dy));
          postInvalidateOnAnimation();
        }
        return true;
      case MotionEvent.ACTION_UP:
        if (start == null) return true;
        getParent().requestDisallowInterceptTouchEvent(false);
        boolean tap = !moved && Math.max(Math.abs(dx), Math.abs(dy)) <= slop;
        boolean turn = swipe && Math.abs(dx) > 38 * density;
        boolean save = live != null;
        if (save) book.savePlacement(start.drag(target, units(dy)));
        start = live = null;
        invalidate();
        if (save) changed.run();
        else if (turn) next.accept(dx < 0 ? 1 : -1);
        else if (tap) performClick();
        return true;
      case MotionEvent.ACTION_POINTER_DOWN:
      case MotionEvent.ACTION_CANCEL:
        getParent().requestDisallowInterceptTouchEvent(false);
        start = live = null;
        invalidate();
        return true;
      default:
        return true;
    }
  }
}
