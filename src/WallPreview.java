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
  boolean moved, swipe, multi;
  String layoutKey;
  float initialSpan;
  int primaryId, secondaryId;

  WallPreview(Main host, boolean fullscreen, Runnable changed, IntConsumer next) {
    super(host);
    book = host.b;
    full = fullscreen;
    this.changed = changed;
    this.next = next;
    slop = ViewConfiguration.get(host).getScaledTouchSlop();
    density = getResources().getDisplayMetrics().density;
    setContentDescription(full ? "单指拖动，双指缩放图片或文字，轻点返回" : "单指拖动，双指缩放图片或文字，轻点放大，横滑顶部换图");
    setBackgroundColor(full ? Color.BLACK : Color.WHITE);
  }

  void show(int i, Bitmap image) {
    index = i;
    layoutKey = book.layoutKey(i);
    start = live = null;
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
    Placement p = live == null ? book.placement(layoutKey) : live;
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
      String label =
          target == Placement.IMAGE
              ? "图片  " + Math.round(p.zoom * 100) + "%"
              : target == Placement.TEXT
                  ? "卡片  " + Math.round(p.size * 100) + "%"
                  : "留白  " + p.top + "%";
      float mid = bounds.centerX(), line = bounds.top + 38 * density;
      pen.setColor(0xcc151515);
      g.drawRoundRect(
          mid - 51 * density,
          line - 18 * density,
          mid + 51 * density,
          line + 8 * density,
          14 * density,
          14 * density,
          pen);
      pen.setTextSize(13 * density);
      pen.setTextAlign(Paint.Align.CENTER);
      pen.setColor(Color.WHITE);
      g.drawText(label, mid, line, pen);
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

  float planeX(float px) {
    return (px - bounds.left) * 1000f / bounds.width();
  }

  float planeY(float py) {
    return units(py - bounds.top);
  }

  void end(boolean save) {
    getParent().requestDisallowInterceptTouchEvent(false);
    boolean dirty = save && live != null;
    if (dirty) book.savePlacement(layoutKey, live);
    start = live = null;
    multi = false;
    invalidate();
    if (dirty) changed.run();
  }

  void update(MotionEvent e) {
    int a = e.findPointerIndex(primaryId);
    if (a < 0) return;
    float x = e.getX(a), y = e.getY(a), factor = 1;
    if (secondaryId >= 0) {
      int j = e.findPointerIndex(secondaryId);
      if (j < 0) return;
      factor = (float) Math.hypot(e.getX(j) - x, e.getY(j) - y) / initialSpan;
      x = (x + e.getX(j)) / 2;
      y = (y + e.getY(j)) / 2;
    }
    float dx = x - downX, dy = y - downY;
    if (!moved && Math.max(Math.abs(dx), Math.abs(dy)) > slop) {
      moved = true;
      swipe = target == Placement.NONE && next != null && Math.abs(dx) > Math.abs(dy) * 1.35f;
      if (swipe) getParent().requestDisallowInterceptTouchEvent(true);
      else if (target != Placement.NONE) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }
    if (!moved || swipe || target == Placement.NONE) return;
    live =
        start.change(
            target, dx * 1000f / bounds.width(), units(dy), factor, planeX(downX), planeY(downY));
    if (art != null) {
      float[] wh = Book.imageSize(art, live, 1000f * bounds.height() / bounds.width());
      live = live.bounded(wh[0], wh[1]);
    }
    postInvalidateOnAnimation();
  }

  public boolean onTouchEvent(MotionEvent e) {
    if (!ready || bounds.isEmpty()) return false;
    int action = e.getActionMasked();
    if (action == MotionEvent.ACTION_DOWN) {
      primaryId = e.getPointerId(0);
      secondaryId = -1;
      downX = e.getX();
      downY = e.getY();
      start = book.placement(layoutKey);
      moved = swipe = multi = false;
      live = null;
      target =
          start.hit(
              planeX(downX), planeY(downY), Caption.height(book.word(index)), units(15 * density));
      if (target == Placement.NONE && art != null && planeY(downY) > start.top * 21)
        target = Placement.IMAGE;
      if (target != Placement.NONE) getParent().requestDisallowInterceptTouchEvent(true);
      return true;
    }
    if (start == null) return true;
    switch (action) {
      case MotionEvent.ACTION_POINTER_DOWN:
        if (e.getPointerCount() != 2) {
          end(true);
          return true;
        }
        getParent().requestDisallowInterceptTouchEvent(true);
        start = live == null ? start : live;
        downX = (e.getX(0) + e.getX(1)) / 2;
        downY = (e.getY(0) + e.getY(1)) / 2;
        initialSpan = Math.max(1, (float) Math.hypot(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0)));
        primaryId = e.getPointerId(0);
        secondaryId = e.getPointerId(1);
        int focus =
            start.hit(
                planeX(downX),
                planeY(downY),
                Caption.height(book.word(index)),
                units(10 * density));
        target =
            target == Placement.TEXT || focus == Placement.TEXT || art == null
                ? Placement.TEXT
                : Placement.IMAGE;
        moved = multi = true;
        swipe = false;
        return true;
      case MotionEvent.ACTION_MOVE:
        update(e);
        return true;
      case MotionEvent.ACTION_POINTER_UP:
        update(e);
        if (live != null) start = live;
        int left = e.getActionIndex() == 0 ? 1 : 0;
        primaryId = e.getPointerId(left);
        secondaryId = -1;
        downX = e.getX(left);
        downY = e.getY(left);
        return true;
      case MotionEvent.ACTION_UP:
        update(e);
        boolean tap = !moved && !multi;
        float dx = e.getX() - downX;
        boolean turn = swipe && Math.abs(dx) > 38 * density;
        end(true);
        if (turn) next.accept(dx < 0 ? 1 : -1);
        else if (tap) performClick();
        return true;
      case MotionEvent.ACTION_CANCEL:
        end(false);
        return true;
      default:
        return true;
    }
  }
}
