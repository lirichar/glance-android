package ink.glance.study;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;

final class Scenes {
  static final int MODE = 11;
  final Main a;
  final Book b;

  Scenes(Main a) {
    this.a = a;
    b = a.b;
  }

  static String stat(Book b, int i, String key) {
    return "sceneStat:" + key + ":" + b.layoutKey(i);
  }

  static void mark(Book b, int i, String key) {
    String k = stat(b, i, key);
    b.put(k, b.num(k, 0) + 1);
  }

  void open() {
    a.reset("课程    /    场景回忆");
    a.backPage = a::study;
    a.heading("场景回忆", "返回课程", a.backPage).setTextSize(26);
    List<Integer> ids = b.range("scope");
    ids.removeIf(i -> b.art(i).isEmpty());
    if (ids.isEmpty()) {
      a.text("当前范围还没有插画。先给词条配一张图，再回来练习。");
      a.btn("去配图", () -> a.openWall(b.range("scope").get(0)));
      return;
    }
    Collections.shuffle(ids);
    ids.sort(
        Comparator.<Integer>comparingInt(i -> b.num(stat(b, i, "miss"), 0))
            .reversed()
            .thenComparingInt(i -> b.num(stat(b, i, "lock"), 0) > 0 ? 0 : 1)
            .thenComparingInt(i -> b.num(stat(b, i, "try"), 0))
            .thenComparingInt(i -> -b.weakness(i)));
    int viewed = 0, tried = 0, right = 0;
    for (int i : ids) {
      viewed += b.num(stat(b, i, "lock"), 0);
      tried += b.num(stat(b, i, "try"), 0);
      right += b.num(stat(b, i, "right"), 0);
    }
    a.hint("看插画想单词。先练上次没想起来的词，再练设过锁屏的图。");
    a.space(16);
    a.button("开始回忆    " + Math.min(5, ids.size()) + " 张", true, () -> a.begin(ids, MODE));
    a.space(12);
    a.heading("本组插画", b.role(), null);
    a.text("首次答对 " + right + " / " + tried + "    ·    设为锁屏 " + viewed + " 次");
    a.hint("仅统计一瞥直接设置成功的次数，不代表实际浏览次数。场景练习不改变课程掌握度。");
    List<Integer> missed = new ArrayList<>();
    for (int i : ids) if (b.num(stat(b, i, "miss"), 0) > 0) missed.add(i);
    if (!missed.isEmpty()) {
      a.gap();
      a.heading("再看一遍", "点按查看壁纸", null);
      for (int i : missed) a.entry(2, b.word(i)[3], b.word(i)[6], () -> a.openWall(i));
    }
  }

  void ask(Lesson.Task task) {
    int i = task.i;
    a.reset(
        task.recall
            ? "隔题回想"
            : "场景回忆    " + (a.lesson.basePosition() + 1) + " / " + a.lesson.baseCount());
    a.meter(a.lesson.basePosition(), a.lesson.baseCount());
    a.activeMode = MODE;
    a.accepting = false;
    a.instruction = a.label("看画面，想一想对应的词", 17, Main.INK);
    a.instruction.setGravity(Gravity.CENTER);
    a.add(a.instruction);
    ImageView picture = new ImageView(a);
    picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
    picture.setBackground(a.paper(0xfff6f6f6, 0xfff6f6f6));
    picture.setClipToOutline(true);
    a.page.addView(
        picture,
        -1,
        a.dp(Math.min(360, a.getResources().getConfiguration().screenHeightDp * 42 / 100)));
    int ticket = a.epoch;
    a.work(
        a.io,
        () -> {
          Bitmap pic = null;
          try {
            pic = b.image(i);
          } catch (Exception ignored) {
          }
          Bitmap result = pic;
          a.ui(
              () -> {
                if (ticket != a.epoch) {
                  if (result != null) result.recycle();
                  return;
                }
                if (result != null) {
                  picture.setImageBitmap(result);
                  a.accepting = true;
                } else {
                  a.accepting = false;
                  a.toast("无法打开插画，请重新关联");
                  a.go(1);
                }
              });
        });
    a.gap();
    List<Integer> options = new ArrayList<>(), pool = b.range("scope");
    Collections.shuffle(pool);
    for (int n = 0; n < b.words.size(); n++) if (!pool.contains(n)) pool.add(n);
    Set<String> used = new HashSet<>();
    options.add(i);
    used.add(b.word(i)[3]);
    for (int j : pool) {
      if (options.size() == 4) break;
      if (!b.art(j).equals(b.art(i))
          && !b.word(j)[6].equals(b.word(i)[6])
          && used.add(b.word(j)[3])) options.add(j);
    }
    Runnable pass = () -> a.answer(i, true, MODE, ""), miss = () -> a.answer(i, false, MODE, "");
    if (options.size() == 1) {
      a.button(
          "揭晓答案",
          true,
          () -> {
            if (!a.accepting) return;
            a.accepting = false;
            a.reset("场景回忆");
            a.instruction = a.label(b.word(i)[3], 26, Main.INK);
            a.add(a.instruction);
            a.text(b.word(i)[6]);
            a.text(b.word(i)[7]);
            a.accepting = true;
            a.pair("没想起", miss, "想起来了", pass);
          });
      return;
    }
    Collections.shuffle(options);
    if (task.slot >= 0 && task.slot < options.size() && options.get(task.slot) == i)
      Collections.swap(options, task.slot, (task.slot + 1) % options.size());
    task.slot = options.indexOf(i);
    LinearLayout row = null;
    for (int n = 0; n < options.size(); n++) {
      if (n % 2 == 0) {
        row = a.box(true);
        a.add(row);
      }
      int j = options.get(n);
      TextView button =
          a.action(b.word(j)[3], false, () -> a.answer(i, i == j, MODE, b.word(j)[3]));
      button.setMinHeight(a.dp(56));
      button.setTextSize(18);
      a.cell(row, button);
    }
    a.btn("想不起来", miss);
  }
}
