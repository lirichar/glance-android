package ink.glance.study;

import android.app.AlertDialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.InputStream;

final class Journal {
  final Main a;
  final Book b;
  static final int[] AT = {1, 3, 10};
  static final int[][] ART = {{0, 44, 29}, {2, 16, 36}, {39, 12, 35}};
  static final String[] TITLES = {
    "窗边的雨", "图书馆的书签", "数星星", "海边的约定", "折起来的地图", "初雪", "半个苹果", "午间的小店", "山顶的回声"
  };
  static final String[] NOTES = {
    "我在窗上写了一个「あ」。等雨停了，你还记得「あめ」吗？",
    "今天读到哪一页了？把「本を読む」写在书签上，明天就从这句开始。",
    "今晚数到了第十颗星。每一颗都像我们一起练过的一组题。",
    "海浪退下去的时候，沙地上还留着「うみ」。下次一起把它念出来吧。",
    "我把地图折成小船。下次听到「ちず」，就想想它从哪座桥下漂过。",
    "第一场雪落在袖口。我想起了我们在海边写字的那一天。",
    "苹果一人一半。试着慢慢念，り、ん、ご，正好三拍。",
    "点餐轮到你啦。刚才那句「寿司を食べます」，还能一口气说完吗？",
    "对着山谷喊一声「やま」。你听，连回声也来陪我们复习了。"
  };

  Journal(Main a) {
    this.a = a;
    b = a.b;
  }

  int count() {
    int n = 0;
    for (int at : AT) if (b.sessions(b.role()) >= at) n++;
    return n;
  }

  String progress() {
    return count() + " / 3";
  }

  String address() {
    String name = b.get("nickname", "");
    return name.isEmpty() ? "" : name + "，";
  }

  void feedback() {
    if (b.num("companionNotes", 1) == 0) return;
    int role = Club.index(b.role());
    String phrase =
        role == 0
            ? "今天这页，记下了。"
            : role == 1 ? "今天的画面，明天再想一次吧。" : role == 2 ? "这一组的节奏很好。" : "今天的练习完成了。";
    if (!a.lesson.errors.isEmpty()) {
      int i = a.lesson.errors.iterator().next();
      phrase = "下次一起再认一遍「" + b.word(i)[3] + "」吧。";
    }
    if (a.unlock >= 0) {
      int slot = a.unlock;
      a.entry(3, "解锁了新场景", title(slot), () -> story(slot));
    } else a.hint(b.role() + "    " + address() + phrase);
  }

  String title(int j) {
    int idx = Club.index(b.role());
    return idx < 0 ? new String[] {"初次见面", "又见面了", "一起走过十组"}[j] : TITLES[idx * 3 + j];
  }

  void show() {
    a.reset("我的    /    伙伴手帐");
    a.backPage = () -> a.go(4);
    a.heading("伙伴手帐", "返回我的", a.backPage).setTextSize(26);
    a.companionLink();
    int n = b.sessions(b.role());
    a.heading("一起完成 " + n + " 组", "已解锁 " + progress(), null);
    a.meter(Math.min(10, n), 10);
    a.hint("每门课当天首次完成新课或复习，各记一组。原有插画始终可用。");
    a.gap();
    for (int j = 0; j < 3; j++) {
      int slot = j;
      if (n >= AT[j]) a.entry(2, title(j), "读留言", () -> story(slot));
      else {
        a.heading("场景 0" + (j + 1), "还差 " + (AT[j] - n) + " 组", null);
        a.hairline();
      }
    }
    a.gap();
    a.entry(
        4,
        "怎么称呼你",
        b.get("nickname", "未设置"),
        () -> {
          EditText e = new EditText(a);
          e.setText(b.get("nickname", ""));
          e.setSingleLine();
          e.setHint("留空取消称呼");
          e.setFilters(
              new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(16)});
          new AlertDialog.Builder(a)
              .setTitle("怎么称呼你")
              .setView(e)
              .setNegativeButton("取消", null)
              .setPositiveButton(
                  "保存",
                  (d, w) -> {
                    b.set("nickname", a.val(e));
                    show();
                  })
              .show();
        });
    boolean notes = b.num("companionNotes", 1) == 1;
    a.entry(
        1,
        "课后留言",
        notes ? "开启" : "关闭",
        () -> {
          b.put("companionNotes", notes ? 0 : 1);
          show();
        });
  }

  void story(int slot) {
    if (slot < 0 || slot >= count()) return;
    int idx = Club.index(b.role());
    a.reset("伙伴手帐    /    0" + (slot + 1));
    a.backPage = this::show;
    a.heading(title(slot), "返回手帐", a.backPage).setTextSize(25);
    String file = idx < 0 ? b.get("ref" + b.role(), "") : Club.sample(b.role(), ART[idx][slot]);
    if (!file.isEmpty()) {
      ImageView photo = new ImageView(a);
      photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
      a.page.addView(photo, -1, a.dp(344));
      int ticket = a.epoch;
      a.work(
          a.io,
          () -> {
            try (InputStream in = b.openArt(file)) {
              BitmapFactory.Options opts = new BitmapFactory.Options();
              opts.inSampleSize = 2;
              Bitmap pic = BitmapFactory.decodeStream(in, null, opts);
              a.ui(
                  () -> {
                    if (a.epoch == ticket) photo.setImageBitmap(pic);
                    else if (pic != null) pic.recycle();
                  });
            }
          });
    }
    a.gap();
    a.hint(b.role());
    a.text(
        address()
            + (idx < 0
                ? new String[] {"一起写下了第一行。", "第三次一起练习了，明天还见。", "第十组练习完成了，挑一张最喜欢的锁屏吧。"}[slot]
                : NOTES[idx * 3 + slot]));
    a.gap();
    a.btn("回到手帐", this::show);
  }
}
