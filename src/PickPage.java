package ink.glance.study;

import android.app.*;
import android.graphics.*;
import android.os.Build;
import android.view.*;
import android.widget.*;

final class PickPage {
  final Main a;
  final Book b;

  PickPage(Main host) {
    a = host;
    b = a.b;
  }

  void open() {
    show(b.num("smartWalls", 0) == WallPicks.HISTORY ? WallPicks.HISTORY : WallPicks.SCOPE);
  }

  void show(int source) {
    a.reset("壁纸    /    推荐");
    a.backPage = a::wall;
    WallPicks picks = new WallPicks(b, source);
    int n = picks.ids.size(), live = b.pinned() ? b.num("smartWalls", 0) : 0;
    boolean fixed = b.num("fixed", 0) == 1;
    a.heading("按进度推荐", "返回壁纸", a.backPage).setTextSize(26);
    if (picks.hasHistory || source == WallPicks.HISTORY) {
      LinearLayout options = a.box(true);
      a.add(options);
      for (int type : new int[] {WallPicks.SCOPE, WallPicks.HISTORY}) {
        TextView choice =
            a.action(
                type == WallPicks.SCOPE ? "当前范围" : "含全部已学",
                type == source,
                () -> {
                  if (source != type) show(type);
                });
        choice.setSelected(type == source);
        a.cell(options, choice);
      }
    }
    a.space(10);
    a.hint("优先错题、今天新学和到期项。点按查看锁屏，不改变学习范围。");
    a.space(8);
    if (n == 0) {
      a.btn("选择学习范围", () -> a.go(3));
      return;
    }
    if (live != source) {
      a.button(
          (fixed ? "用于固定相册" : "用推荐轮换") + "     " + n + " 张",
          true,
          () -> {
            String action =
                fixed
                    ? "更新「一瞥轮换」的 15 张照片，部分词条会重复。"
                    : b.num("mode", 0) == 0 ? "将开启每次熄屏更换，下一次熄屏时覆盖当前锁屏。" : "保留当前更换频率，下次换图开始使用推荐。";
            a.confirm(
                action
                    + "\n\n"
                    + (source == WallPicks.HISTORY ? "从当前范围和全部已学词条中推荐。" : "仅从当前学习范围中推荐。")
                    + "之后随学习进度自动调整。",
                () -> apply(source));
          });
    } else {
      a.btn(fixed ? "停止推荐，按学习范围同步" : "停止推荐，恢复原轮换范围", () -> apply(WallPicks.OFF));
    }
    a.space(5);
    a.heading((live == source ? "使用中 · " : "推荐 ") + n + " 张", "随进度更新", null);
    for (int i : picks.ids) row(i, picks.reasons.get(i));
    if (Build.VERSION.SDK_INT >= 29)
      a.entry(2, "导出这组壁纸", "仅本次", () -> Gallery.confirm(a, picks.ids));
  }

  void apply(int source) {
    boolean fixed = b.num("fixed", 0) == 1;
    b.put("smartWalls", source);
    if (fixed) b.set("wallCourse", b.courseId);
    if (!fixed) {
      if (b.num("mode", 0) == 0 && source != WallPicks.OFF) a.rotate(1);
      else if (!b.pinned()) a.rotate(b.num("mode", 0));
      else a.restoreRotation();
    }
    a.wall();
    if (fixed) FixedAlbum.sync(a, true);
    else if (b.num("mode", 0) != 0) a.toast(source == WallPicks.OFF ? "已恢复原轮换范围" : "推荐将随进度更新");
  }

  void row(int i, String reason) {
    LinearLayout line = a.box(true);
    line.setMinimumHeight(a.dp(78));
    line.setGravity(Gravity.CENTER_VERTICAL);
    String[] w = b.word(i);
    FrameLayout art = new FrameLayout(a);
    art.setBackground(a.paper(0xfff4f4f4, 0xffeeeeee));
    art.setClipToOutline(true);
    line.addView(art, a.dp(51), a.dp(58));
    if (b.art(i).isEmpty()) {
      TextView symbol = a.label(w[0], 24, Main.INK);
      symbol.setGravity(Gravity.CENTER);
      art.addView(symbol, -1, -1);
    } else a.portrait(art, i, false, 8);
    LinearLayout text = a.box(false);
    text.setPadding(a.dp(14), 0, a.dp(5), 0);
    TextView name =
        a.label(
            (b.vocab() ? "" : w[0] + "  " + w[1] + "     ")
                + w[3]
                + (w[3].equals(w[6]) ? "" : " · " + w[6]),
            17,
            Main.INK);
    text.addView(name);
    text.addView(a.label(reason, 13, Main.MUTE));
    line.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
    ImageView arrow = new ImageView(a);
    arrow.setImageDrawable(a.icon(5, Main.MUTE, 16));
    line.addView(arrow);
    line.setOnClickListener(v -> preview(i));
    a.add(line);
    a.hairline();
  }

  void preview(int i) {
    Dialog dialog = new Dialog(a, android.R.style.Theme_Material_Light_NoActionBar_Fullscreen);
    ImageView image = new ImageView(a);
    int paper = b.placement(i).dark == 1 ? Color.BLACK : Color.WHITE;
    image.setBackgroundColor(paper);
    Window window = dialog.getWindow();
    window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(paper));
    WindowManager.LayoutParams params = window.getAttributes();
    params.layoutInDisplayCutoutMode =
        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
    window.setAttributes(params);
    image.setScaleType(ImageView.ScaleType.FIT_CENTER);
    image.setContentDescription(b.tag(i) + " 锁屏预览，点按返回");
    image.setOnClickListener(v -> dialog.dismiss());
    dialog.setContentView(image);
    dialog.show();
    window.setLayout(
        WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
    window.getDecorView().setSystemUiVisibility(5894);
    a.work(
        a.io,
        () -> {
          Bitmap picture = b.render(i, 720);
          a.ui(
              () -> {
                if (dialog.isShowing()) image.setImageBitmap(picture);
                else picture.recycle();
              });
        });
  }
}
