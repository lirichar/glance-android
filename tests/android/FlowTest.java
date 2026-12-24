package ink.glance.study;

import static org.junit.Assert.*;

import android.view.*;
import android.widget.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, qualifiers = "w360dp-h780dp-mdpi")
public class FlowTest {
  Main a;

  void show(String s) {
    View root = a.getWindow().getDecorView();
    root.measure(
        View.MeasureSpec.makeMeasureSpec(360, 1073741824),
        View.MeasureSpec.makeMeasureSpec(780, 1073741824));
    root.layout(0, 0, 360, 780);
    System.out.println("Page " + s + " " + a.page.getHeight() + " scroll=" + a.scroll.getHeight());
    try {
      android.graphics.Bitmap bm =
          android.graphics.Bitmap.createBitmap(360, 780, android.graphics.Bitmap.Config.ARGB_8888);
      root.draw(new android.graphics.Canvas(bm));
      try (java.io.FileOutputStream f = new java.io.FileOutputStream(s + ".png")) {
        bm.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, f);
      }
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  void flush() throws Exception {
    a.io.submit(() -> {}).get();
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  }

  boolean click(View v, String label) {
    if (v instanceof TextView
        && ((TextView) v).getText().toString().startsWith(label)
        && v.isClickable()) return v.performClick();
    if (v instanceof ViewGroup) {
      ViewGroup g = (ViewGroup) v;
      for (int j = 0; j < g.getChildCount(); j++) if (click(g.getChildAt(j), label)) return true;
    }
    return false;
  }

  void tap(String s) {
    assertTrue(s, click(a.page, s));
  }

  void listenAndChoose(int target) {
    TextView listen = a.page.findViewWithTag(Integer.valueOf(target));
    ViewGroup row = (ViewGroup) listen.getParent();
    View choice = row.getChildAt(1);
    assertFalse(choice.isEnabled());
    listen.performClick();
    assertTrue(choice.isEnabled());
    choice.performClick();
  }

  @Test
  public void independentSkills() {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      a.go(1);
      java.util.List<Integer> one = java.util.Collections.singletonList(11);
      a.begin(one, 3);
      a.answer(11, true, 3, "白色");
      assertEquals(0, a.seen(11));
      assertEquals(0, a.b.level(11));
      int today = a.b.today();
      for (int m : Memory.MODES) {
        Memory c = new Memory();
        c.review(true, today - 2, false, -1);
        a.b.set("fs" + m + "し", c.save());
      }
      for (int m : Memory.MODES) {
        assertTrue(a.b.level(11) < 100);
        a.begin(one, m);
        a.answer(11, true, m, "");
      }
      assertEquals(100, a.b.level(11));
      a.begin(one, 8);
      a.answer(11, false, 8, "ツ");
      assertEquals(5, a.b.solid(11));
      assertEquals(17, a.b.card(11, 8).wrong);
      assertEquals(8, a.b.nextSkill(11, true));
      a.begin(one, 3);
      a.answer(11, true, 3, "白色");
      assertEquals(5, a.b.solid(11));
      a.kanaPage.detail(11);
      show("weak");
    }
  }

  @Test
  public void run() throws Exception {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      flush();
      show("today");
      a.go(1);
      show("study");
      a.start(false);
      show("new");
      tap("开始答题");
      show("quiz");
      listenAndChoose(0);
      show("answer");
      assertEquals(1, a.right);
      tap("下一题");
      tap("开始答题");
      tap("い");
      assertEquals(2, a.right);
      tap("下一题");
      tap("开始答题");
      tap("ウ");
      assertEquals(3, a.right);
      tap("下一题");
      tap("开始答题");
      listenAndChoose(3);
      tap("下一题");
      tap("开始答题");
      tap("オ");
      assertEquals(5, a.right);
      assertEquals(a.b.day(), a.b.get("done", ""));
      assertEquals(0, a.b.level(0));
      tap("继续本组");
      assertEquals(10, a.mode);
      a.go(1);
      a.kanaPage.chart();
      show("chart");
      a.kanaPage.detail(45);
      show("detail");
      a.onBackPressed();
      a.go(2);
      flush();
      show("wall");
      assertTrue(a.previewView.ready);
      byte[] jpg = a.b.prepare(a.current);
      android.graphics.Bitmap pic =
          android.graphics.BitmapFactory.decodeByteArray(jpg, 0, jpg.length);
      assertEquals(1080, pic.getWidth());
      assertTrue(pic.getHeight() > 2000);
      pic.recycle();
      Gallery.choose(a);
      assertTrue(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().isShowing());
      org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().dismiss();
      a.go(3);
      a.go(4);
    }
  }
}
