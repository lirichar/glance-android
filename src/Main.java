package ink.glance.study;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.speech.tts.TextToSpeech;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public class Main extends Activity {
  Book b;
  Provider api;
  LinearLayout page, nav;
  ScrollView scroll;
  TextToSpeech voice;
  boolean ready;
  int tab, current;
  volatile int epoch;
  boolean onWall;
  TextView progress;
  final ExecutorService io = Executors.newSingleThreadExecutor();
  final ExecutorService network = Executors.newSingleThreadExecutor();
  static final int INK = 0xff151515, MUTE = 0xff666666, WHITE = -1;

  int dp(int n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  void toast(String s) {
    Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
  }

  void ui(Runnable r) {
    runOnUiThread(
        () -> {
          if (!isDestroyed()) r.run();
        });
  }

  interface Job {
    void run() throws Exception;
  }

  void work(ExecutorService executor, Job job) {
    executor.execute(
        () -> {
          try {
            job.run();
          } catch (Exception e) {
            String msg =
                e instanceof IOException
                        && e.getMessage() != null
                        && e.getMessage().startsWith("接口返回")
                    ? e.getMessage()
                    : "操作失败，请检查文件、权限或接口配置";
            ui(() -> toast(msg));
          }
        });
  }

  LinearLayout box(boolean horizontal) {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(horizontal ? 0 : 1);
    return l;
  }

  GradientDrawable paper(int fill, int stroke) {
    GradientDrawable d = new GradientDrawable();
    d.setCornerRadius(dp(12));
    d.setColor(fill);
    d.setStroke(dp(1), stroke);
    return d;
  }

  TextView label(String text, int size, int color) {
    TextView v = new TextView(this);
    v.setText(text);
    v.setTextSize(size);
    v.setTextColor(color);
    v.setIncludeFontPadding(false);
    v.setPadding(0, dp(6), 0, dp(6));
    if (size >= 24) v.setTypeface(Typeface.DEFAULT_BOLD);
    return v;
  }

  void add(View v) {
    page.addView(v, -1, -2);
  }

  void text(String s) {
    add(label(s, 15, INK));
  }

  void hint(String s) {
    add(label(s, 13, MUTE));
  }

  void title(String s) {
    add(label(s, 29, INK));
  }

  void gap() {
    View v = new View(this);
    page.addView(v, -1, dp(15));
  }

  void rule() {
    gap();
    View v = new View(this);
    v.setBackgroundColor(0xffdddddd);
    page.addView(v, -1, dp(1));
    gap();
  }

  TextView action(String s, boolean black, Runnable r) {
    TextView v = label(s, 15, black ? WHITE : INK);
    v.setBackground(paper(black ? INK : WHITE, black ? INK : 0xffd8d8d8));
    v.setGravity(Gravity.CENTER);
    v.setMinHeight(dp(50));
    v.setPadding(dp(7), dp(10), dp(7), dp(10));
    v.setOnClickListener(
        x -> {
          x.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
          r.run();
        });
    return v;
  }

  void button(String s, boolean black, Runnable r) {
    add(action(s, black, r));
    page.addView(new View(this), -1, dp(9));
  }

  void btn(String s, Runnable r) {
    button(s, false, r);
  }

  void cell(LinearLayout row, View v) {
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
    lp.setMargins(dp(3), dp(4), dp(3), dp(4));
    row.addView(v, lp);
  }

  void pair(String a, Runnable x, String d, Runnable y) {
    LinearLayout row = box(true);
    add(row);
    cell(row, action(a, false, x));
    cell(row, action(d, false, y));
  }

  EditText input(String name, String value) {
    hint(name);
    EditText e = new EditText(this);
    e.setText(value);
    e.setTextSize(16);
    e.setTextColor(INK);
    e.setBackground(paper(0xfffafafa, 0xffdddddd));
    e.setPadding(dp(12), dp(12), dp(12), dp(12));
    add(e);
    return e;
  }

  String val(EditText e) {
    return e.getText().toString().trim();
  }

  void confirm(String s, Runnable r) {
    new AlertDialog.Builder(this)
        .setMessage(s)
        .setNegativeButton("取消", null)
        .setPositiveButton("继续", (d, w) -> r.run())
        .show();
  }

  void reset(String section) {
    onWall = false;
    epoch++;
    page.removeAllViews();
    scroll.scrollTo(0, 0);
    nav.removeAllViews();
    String[] names = {"今日", "练习", "壁纸", "词库", "我的"};
    for (int j = 0; j < 5; j++) {
      int i = j;
      cell(nav, action(names[j], tab == i, () -> go(i)));
    }
    hint("一 瞥     /     " + section);
    gap();
  }

  void go(int i) {
    quiz = false;
    tab = i;
    switch (i) {
      case 0:
        home();
        break;
      case 1:
        study();
        break;
      case 2:
        wall();
        break;
      case 3:
        library();
        break;
      default:
        settings();
    }
  }

  protected void onCreate(Bundle state) {
    super.onCreate(state);
    b = new Book(this);
    b.installClub();
    api = new Provider(b);
    getWindow().setNavigationBarColor(WHITE);
    getWindow().setStatusBarColor(WHITE);
    getWindow().getDecorView().setSystemUiVisibility(8208);
    LinearLayout root = box(false);
    root.setBackgroundColor(WHITE);
    if (Build.VERSION.SDK_INT >= 35)
      root.setOnApplyWindowInsetsListener(
          (v, w) -> {
            android.graphics.Insets in =
                w.getInsets(
                    WindowInsets.Type.systemBars()
                        | WindowInsets.Type.ime()
                        | WindowInsets.Type.displayCutout());
            v.setPadding(in.left, in.top, in.right, in.bottom);
            return w;
          });
    scroll = new ScrollView(this);
    page = box(false);
    page.setPadding(dp(21), dp(18), dp(21), dp(26));
    scroll.addView(page);
    root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    nav = box(true);
    nav.setPadding(dp(6), dp(6), dp(6), dp(7));
    root.addView(nav, -1, -2);
    setContentView(root);
    voice =
        new TextToSpeech(
            this,
            status ->
                ui(
                    () ->
                        ready =
                            status == 0 && voice != null && voice.setLanguage(Locale.JAPAN) >= 0));
    current = b.num("last", 0);
    if (!b.range("scope").contains(current)) current = b.range("scope").get(0);
    Reminder.schedule(this);
    go(0);
  }

  protected void onDestroy() {
    if (voice != null) voice.shutdown();
    io.shutdown();
    network.shutdownNow();
    super.onDestroy();
  }

  public void onBackPressed() {
    if (quiz) {
      confirm(
          "退出本组？已答题目的成绩会保留。",
          () -> {
            quiz = false;
            go(1);
          });
    } else if (tab != 0) go(0);
    else super.onBackPressed();
  }

  void say(String s) {
    if (ready) voice.speak(s, 0, null, "ja");
    else toast("请在系统文字转语音设置中安装日语语音，之后重开应用");
  }

  int seen(int i) {
    return b.num("seen" + b.id(i), 0);
  }

  List<Integer> candidates(boolean old) {
    List<Integer> list = b.range("scope");
    list.removeIf(
        i -> old ? seen(i) == 0 || b.get("first" + b.id(i), "").equals(b.day()) : seen(i) > 0);
    Collections.shuffle(list);
    if (old) list.sort((x, y) -> b.level(x) - b.level(y));
    return list;
  }

  boolean done(boolean old) {
    return b.day().equals(b.get(old ? "review" : "new", ""));
  }

  void home() {
    reset(b.day().replace("-", "  .  "));
    title("今天，读一点。");
    TextView who =
        label(
            b.role() + "    /    " + Club.stage(b.sessions(b.role())) + "    ·    切换学习伙伴  →",
            14,
            INK);
    who.setOnClickListener(v -> companions());
    add(who);
    int learned = 0;
    for (int i = 0; i < b.words.size(); i++) if (seen(i) > 0) learned++;
    hint("五十音   /   已学 " + learned + "  ·  共 46      累计打卡 " + b.num("days", 0) + " 天");
    gap();
    String[] a = b.word(current);
    TextView hero = label(a[0] + "   " + a[1] + "    " + a[2], 48, INK);
    hero.setGravity(17);
    hero.setBackground(paper(0xfff6f6f6, 0xffeeeeee));
    hero.setMinHeight(dp(154));
    hero.setOnClickListener(v -> say(a[0]));
    add(hero);
    gap();
    title(a[3] + "   " + a[4]);
    hint(b.kana(current) + "    /    " + a[5] + "    ·    " + a[6]);
    text(a[7]);
    hint(a[8]);
    gap();
    pair("▷  听单词", () -> say(a[4]), "▷  听例句", () -> say(a[7]));
    rule();
    tasks();
    btn(
        "换一张学习卡",
        () -> {
          List<Integer> list = b.range("scope");
          current = list.get((list.indexOf(current) + 1) % list.size());
          home();
        });
  }

  String scopeKey() {
    StringBuilder result = new StringBuilder();
    for (int i : b.range("scope")) result.append(b.id(i));
    return result.toString();
  }

  Round pending(boolean old) {
    StringBuilder alphabet = new StringBuilder();
    for (int j = 0; j < b.words.size(); j++) alphabet.append(b.id(j));
    return Round.read(
        b.get(old ? "pendingReview" : "pendingNew", ""), b.day(), scopeKey(), alphabet.toString());
  }

  void checkpoint() {
    if (mode >= 0) return;
    String key = mode == -2 ? "pendingReview" : "pendingNew";
    StringBuilder keys = new StringBuilder();
    for (int j : pool) keys.append(b.id(j));
    b.set(
        key,
        pos == pool.size() ? "" : Round.save(b.day(), scopeKey(), keys.toString(), pos, right));
  }

  List<Integer> mistakes() {
    List<Integer> wrong = new ArrayList<>();
    for (int j : b.range("scope")) if (b.num("retry" + b.id(j), 0) > 0) wrong.add(j);
    Collections.shuffle(wrong);
    wrong.sort((x, y) -> b.level(x) - b.level(y));
    return wrong;
  }

  void notebook() {
    reset("REVIEW");
    title("错题本");
    List<Integer> wrong = mistakes();
    hint("当前范围还有 " + wrong.size() + " 个易错词。连续答对两次后移出。");
    if (wrong.isEmpty()) {
      btn("回到练习", this::study);
      return;
    }
    gap();
    button("再练一次   ·   " + Math.min(5, wrong.size()) + " 题", true, () -> begin(wrong, 4));
    for (int j : wrong) {
      String[] a = b.word(j);
      rule();
      title(a[0] + "   " + a[1] + "   " + a[2]);
      text(a[3] + "    " + a[4] + "    " + a[5] + "    " + a[6]);
      hint(a[7] + "   " + a[8]);
      hint("掌握度 " + b.level(j) + "%    ·    还需答对 " + b.num("retry" + a[0], 0) + " 次");
      pair("▷ 听单词", () -> say(a[4]), "▷ 听例句", () -> say(a[7]));
    }
  }

  void tasks() {
    for (boolean old : new boolean[] {false, true}) {
      int count = candidates(old).size();
      Round saved = pending(old);
      String msg =
          saved != null
              ? "继续 " + (saved.position + 1) + " / " + saved.questions.size()
              : done(old)
                  ? (count > 0 ? "已完成 · 加练" : "已完成")
                  : count == 0 ? (old ? "次日开放" : "范围内已学完") : Math.min(5, count) + " 题";
      button(
          (old ? "02     复习旧词" : "01     学习新词") + "          " + msg,
          saved != null || (!done(old) && count > 0),
          () -> start(old));
    }
    hint(b.day().equals(b.get("done", "")) ? "✓  今日已打卡" : "完成今天可用的两组即可打卡，无需计时。");
  }

  void history() {
    reset("WEEK");
    title("最近七天");
    hint("每日答题量与正确率   ·   含专项练习");
    java.time.LocalDate today = java.time.LocalDate.now();
    int max = 1;
    for (int d = 0; d < 7; d++) max = Math.max(max, b.num("attempts" + today.minusDays(d), 0));
    for (int d = 0; d < 7; d++) {
      String date = today.minusDays(d).toString();
      int n = b.num("attempts" + date, 0), ok = b.num("hits" + date, 0);
      gap();
      text(
          (d == 0 ? "今天" : date.substring(5))
              + "     "
              + n
              + " 题     "
              + (n == 0 ? "—" : Math.round(100f * ok / n) + "%")
              + (b.num("stamp" + date, 0) == 1 || date.equals(b.get("done", ""))
                  ? "    ✓ 已打卡"
                  : ""));
      ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
      bar.setMax(max);
      bar.setProgress(n);
      bar.setProgressTintList(android.content.res.ColorStateList.valueOf(INK));
      add(bar);
    }
    gap();
    btn("回到练习", this::study);
  }

  void study() {
    reset("PRACTICE");
    title("随手练习");
    btn("近七天    ·    今日已答 " + b.num("attempts" + b.day(), 0) + " 题", this::history);
    hint("范围   /   " + b.get("scope", "あいうえお"));
    tasks();
    gap();
    btn("错题本     /     " + mistakes().size() + " 个待巩固", this::notebook);
    btn("调整学习范围", () -> go(3));
    rule();
    text("专项练习");
    hint("不计入每日任务，成绩仍会影响锁屏频率。");
    String[] modes = {"看假名选读音", "听发音选词", "平片假名配对", "看词选中文"};
    for (int j = 0; j < 4; j++) {
      int m = j;
      btn(
          modes[j],
          () -> {
            List<Integer> list = b.range("scope");
            Collections.shuffle(list);
            begin(list, m);
          });
    }
  }

  List<Integer> pool;
  int pos, mode, right;
  boolean quiz;

  void start(boolean old) {
    Round saved = pending(old);
    if (saved != null) {
      tab = 1;
      pool = saved.questions;
      pos = saved.position;
      right = saved.correct;
      mode = old ? -2 : -1;
      quiz = true;
      question();
      return;
    }
    List<Integer> list = candidates(old);
    if (done(old) && list.isEmpty()) {
      toast("本组已完成");
      return;
    }
    if (list.isEmpty()) {
      toast(old ? "明天可复习今天学过的词" : "请在词库扩大范围");
      return;
    }
    tab = 1;
    begin(list, old ? -2 : -1);
  }

  void begin(List<Integer> list, int m) {
    pool = list.subList(0, Math.min(5, list.size()));
    pos = right = 0;
    mode = m;
    checkpoint();
    quiz = true;
    question();
  }

  void question() {
    int i = pool.get(pos);
    String[] a = b.word(i);
    if (mode == -1) {
      reset("新词预习    " + (pos + 1) + " / " + pool.size());
      title(a[0] + "   " + a[1] + "   " + a[2]);
      rule();
      title(a[3] + "   " + a[6]);
      text(a[4] + "   " + b.kana(i) + "   " + a[5]);
      text(a[7]);
      hint(a[8]);
      gap();
      btn("▷  听读音", () -> say(a[4]));
      button("记住了，答题", true, () -> ask(i));
      return;
    }
    ask(i);
  }

  void ask(int i) {
    int m = (mode < 0 || mode == 4) ? (pos + seen(i)) % 4 : mode;
    String[] a = b.word(i);
    reset("练习    " + (pos + 1) + "  /  " + pool.size());
    title(new String[] {"选择读音", "听发音选词", "选择片假名", "选择中文"}[m]);
    gap();
    if (m == 1) {
      btn("▷   重播", () -> say(a[4]));
      say(a[4]);
      btn(
          "没有声音？改看假名",
          () -> {
            modeFallback(i);
          });
    } else {
      TextView q = label(m == 3 ? a[3] : a[0], 52, INK);
      q.setGravity(17);
      add(q);
    }
    gap();
    int col = new int[] {2, 3, 1, 6}[m];
    List<Integer> ids;
    List<String> labels = new ArrayList<>();
    for (String[] entry : b.words) labels.add(entry[col]);
    ids = Round.options(labels, i, new Random());

    for (int j : ids) btn(b.word(j)[col], () -> answer(i, j == i));
  }

  void modeFallback(int i) {
    int original = mode;
    mode = 0;
    ask(i);
    mode = original;
  }

  void answer(int i, boolean correct) {
    String k = b.id(i);
    if (!quiz || pos >= pool.size() || pool.get(pos) != i) return;
    if (correct) right++;
    int retry = Round.remaining(b.num("retry" + k, 0), correct);
    b.put("retry" + k, retry);
    b.put("attempts" + b.day(), b.num("attempts" + b.day(), 0) + 1);
    if (correct) b.put("hits" + b.day(), b.num("hits" + b.day(), 0) + 1);
    if (seen(i) == 0) b.set("first" + k, b.day());
    b.put("seen" + k, seen(i) + 1);
    b.put("score" + k, Learning.update(b.level(i), correct));
    String[] a = b.word(i);
    reset("答案");
    title(correct ? "✓  答对了" : "再记一次");
    if (retry > 0) hint("已记入错题本   ·   还需答对 " + retry + " 次");
    rule();
    title(a[0] + "    " + a[1] + "    " + a[2]);
    text(a[3] + "   " + a[4] + "   " + a[5] + "   " + a[6]);
    text(a[7]);
    hint(a[8]);
    hint("掌握度  " + b.level(i) + "%");
    gap();
    btn("▷   听一遍", () -> say(a[4]));
    pos++;
    checkpoint();
    if (pos == pool.size()) {
      quiz = false;
      if (mode < 0) {
        if (!done(mode == -2)) {
          b.put("sessions:" + b.role(), b.sessions(b.role()) + 1);
          hint(
              b.role()
                  + "   ·   "
                  + Club.stage(b.sessions(b.role()))
                  + "    一起完成了 "
                  + b.sessions(b.role())
                  + " 组");
        }
        b.set(mode == -1 ? "new" : "review", b.day());
        if ((done(true) || (pending(true) == null && candidates(true).isEmpty()))
            && (done(false) || (pending(false) == null && candidates(false).isEmpty()))
            && !b.day().equals(b.get("done", ""))) {
          b.set("done", b.day());
          b.put("stamp" + b.day(), 1);
          getSystemService(NotificationManager.class).cancel(2);
          b.put("days", b.num("days", 0) + 1);
        }
      }
      button("完成    " + right + " / " + pos + " 正确", true, () -> go(1));
      if (!mistakes().isEmpty()) btn("巩固错题", this::notebook);
    } else button("下一题", true, this::question);
  }

  void library() {
    reset("LIBRARY    /    01");
    title("五十音");
    hint("点选假名调整范围，长按打开单词与插图。");
    gap();
    String scope = b.get("scope", "あいうえお");
    for (int start = 0; start < 46; ) {
      int n = start == 35 || start == 43 ? 3 : 5;
      LinearLayout row = box(true);
      add(row);
      for (int j = 0; j < n; j++) {
        int i = start + j;
        String k = b.id(i);
        boolean selected = scope.contains(k);
        TextView v =
            action(
                k + "\n" + b.level(i) + "%",
                selected,
                () -> {
                  String change = selected ? scope.replace(k, "") : scope + k;
                  if (change.isEmpty()) {
                    toast("至少保留一个假名");
                    return;
                  }
                  b.set("scope", change);
                  int y = scroll.getScrollY();
                  library();
                  scroll.post(() -> scroll.scrollTo(0, y));
                });
        v.setOnLongClickListener(
            x -> {
              current = i;
              edit();
              return true;
            });
        cell(row, v);
      }
      start += n;
    }
    gap();
    pair(
        "全选",
        () -> {
          String s = "";
          for (int i = 0; i < 46; i++) s += b.id(i);
          b.set("scope", s);
          library();
        },
        "仅あ行",
        () -> {
          b.set("scope", "あいうえお");
          library();
        });
    gap();
    button(
        "查看 " + scope.length() + " 张壁纸",
        true,
        () -> {
          current = b.range("scope").get(0);
          go(2);
        });
    for (int i : b.range("scope"))
      btn(
          b.id(i)
              + "     "
              + b.word(i)[3]
              + "    ·    "
              + b.word(i)[6]
              + "       "
              + (b.art(i).isEmpty() ? "纸面" : "有图"),
          () -> {
            current = i;
            edit();
          });
  }

  void preview() {
    int ticket = epoch, i = current;
    ImageView img = new ImageView(this);
    img.setBackground(paper(WHITE, 0xffdddddd));
    img.setContentDescription("点按查看完整壁纸");
    img.setOnClickListener(
        v -> {
          Dialog dialog =
              new Dialog(this, android.R.style.Theme_Material_Light_NoActionBar_Fullscreen);
          ImageView full = new ImageView(this);
          full.setBackgroundColor(INK);
          full.setImageDrawable(img.getDrawable());
          full.setOnClickListener(x -> dialog.dismiss());
          dialog.setContentView(full);
          dialog.show();
          dialog.getWindow().setLayout(-1, -1);
          dialog.getWindow().getDecorView().setSystemUiVisibility(5894);
          work(
              io,
              () -> {
                Bitmap pic = b.render(i, 1080);
                ui(
                    () -> {
                      if (dialog.isShowing()) full.setImageBitmap(pic);
                      else pic.recycle();
                    });
              });
        });
    img.setPadding(2, 2, 2, 2);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(174), dp(363));
    lp.gravity = 17;
    page.addView(img, lp);
    work(
        io,
        () -> {
          Bitmap pic = b.render(i, 540);
          ui(
              () -> {
                if (ticket == epoch) img.setImageBitmap(pic);
                else pic.recycle();
              });
        });
  }

  void next(int delta) {
    List<Integer> list = b.range("scope");
    int p = list.indexOf(current);
    current = list.get(Math.floorMod(p + delta, list.size()));
    wall();
  }

  String modeName() {
    int m = b.num("mode", 0);
    return m == 0 ? "已关闭" : m == 1 ? "每次亮屏" : m == 1440 ? "每天" : m + " 分钟";
  }

  void wall() {
    reset("CANVAS    /    " + modeName());
    title(b.id(current) + "   " + b.word(current)[3] + "  ·  " + b.word(current)[6]);
    hint(
        "已选 "
            + b.range("scope").size()
            + " 张    /    "
            + (b.art(current).isEmpty() ? "黑白纸面" : "已关联插画"));
    preview();
    gap();
    int style = b.num("caption", 1);
    LinearLayout styles = box(true);
    add(styles);
    for (int j = 0; j < 2; j++) {
      int choice = j;
      cell(
          styles,
          action(
              j == 0 ? "A   渐隐页脚" : "B   双栏便签",
              style == j,
              () -> {
                b.put("caption", choice);
                wall();
              }));
    }
    int shift = b.num("shift", 0);
    hint(
        "点按图片放大   /   文字位置   ·   "
            + (shift == 0 ? "底部安全线" : "上移 " + (-shift / 21) + "%")
            + "    /    自动保存");
    pair(
        "↑  上移",
        () -> {
          b.put("shift", Math.max(-252, shift - 42));
          wall();
        },
        "↓  下移",
        () -> {
          b.put("shift", Math.min(0, shift + 42));
          wall();
        });
    btn(b.role() + "    ·    切换学习伙伴", this::companions);
    onWall = true;
    progress = label(b.get("batch", ""), 13, MUTE);
    add(progress);
    if (busy) btn("停止后续生成", () -> stop = true);
    pair("←  上一张", () -> next(-1), "下一张  →", () -> next(1));
    gap();
    button("批量应用所选范围", true, this::rotation);
    pair("编辑这一张", this::edit, "批量生成", () -> generate(b.range("scope")));
    btn("调整学习范围", () -> go(3));
    btn(
        "单次设置当前锁屏",
        () ->
            confirm(
                "将覆盖当前锁屏。自动轮换开启时，下次仍会更换。",
                () -> {
                  int i = current;
                  work(
                      io,
                      () -> {
                        Book.apply(b, i);
                        ui(() -> toast("已设置锁屏"));
                      });
                }));
    btn("导出当前成品", () -> export(true));
    if (b.num("mode", 0) != 0) btn("关闭轮换", () -> rotate(0));
    hint(b.get("error", ""));
    rule();
    title("时钟留白");
    hint("顶部纯色区域 " + b.num("top", 28) + "%   ·   下方预留 16% 给指纹与快捷键");
    pair("－  3%", () -> top(-3), "＋  3%", () -> top(3));
    pair(
        "纯白",
        () -> {
          b.put("dark", 0);
          wall();
        },
        "纯黑",
        () -> {
          b.put("dark", 1);
          wall();
        });
    hint("当前轮换范围    " + b.get("active", "尚未应用"));
  }

  void top(int d) {
    b.put("top", Math.min(43, Math.max(16, b.num("top", 28) + d)));
    wall();
  }

  void permission() {
    if (Build.VERSION.SDK_INT >= 33
        && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0)
      requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 2);
  }

  void rotation() {
    new AlertDialog.Builder(this)
        .setTitle("更换锁屏 · 将覆盖当前壁纸")
        .setItems(
            new String[] {"每次亮屏（熄屏时准备）", "每 15 分钟", "每小时", "每 6 小时", "每天", "关闭轮换"},
            (d, j) -> rotate(new int[] {1, 15, 60, 360, 1440, 0}[j]))
        .show();
  }

  void rotate(int m) {
    b.put("mode", m);
    Intent intent = new Intent(this, Rotation.class);
    if (m == 0) stopService(intent);
    else {
      permission();
      b.set("active", b.get("scope", "あいうえお"));
      try {
        startForegroundService(intent);
      } catch (Exception e) {
        b.put("mode", 0);
        toast("系统未允许启动轮换");
      }
    }
    wall();
  }

  void edit() {
    int i = current;
    String k = b.id(i);
    String[] a = b.word(i);
    reset("EDIT    /    " + k);
    title(a[3] + "    " + a[6]);
    hint(a[4] + "   /   " + b.kana(i) + "    " + a[5]);
    preview();
    gap();
    pair("导入插图", () -> pick(10), "生成插图", () -> generate(Collections.singletonList(i)));
    btn("作品库 · 关联或共享", this::gallery);
    btn(
        "使用黑白纸面",
        () -> {
          b.set(b.artKey(b.role(), i), "");
          edit();
        });
    if (!Club.sample(b.role(), i).isEmpty())
      btn(
          "恢复当前角色内置插画",
          () -> {
            b.set(b.artKey(b.role(), i), Club.sample(b.role(), i));
            edit();
          });
    EditText jp = input("日语例句", a[7]), cn = input("中文翻译", a[8]);
    EditText scene = input("绘画场景（留空跟随例句）", b.get("scene" + k, ""));
    gap();
    btn(
        "用语言模型拟一条例句",
        () -> {
          int ticket = epoch;
          toast("正在请求例句…");
          work(
              network,
              () -> {
                JSONObject result = api.sentence(i);
                String j = result.getString("jp"), z = result.getString("cn");
                ui(
                    () -> {
                      if (epoch == ticket) {
                        jp.setText(j);
                        cn.setText(z);
                      }
                    });
              });
        });
    button(
        "保存修改",
        true,
        () -> {
          if (val(jp).isEmpty()
              || val(cn).isEmpty()
              || val(jp).length() > 30
              || val(cn).length() > 30) {
            toast("例句和翻译需为 1 至 30 字");
            return;
          }
          b.set("jp" + k, val(jp));
          b.set("cn" + k, val(cn));
          b.set("scene" + k, val(scene));
          go(2);
        });
  }

  void gallery() {
    reset("COLLECTION");
    title("作品库");
    hint("当前伙伴   /   " + b.role());
    hint("关联到「" + b.word(current)[3] + "」 · 同一幅图可用于多个词。");
    gap();
    ArrayList<String> names = new ArrayList<>();
    for (String person : Club.NAMES) for (int j = 0; j < 3; j++) names.add(Club.sample(person, j));
    names.add("rain");
    for (String f : getFilesDir().list())
      if (f.startsWith("art-")) {
        boolean reference = false;
        for (Map.Entry<String, ?> e : b.p.getAll().entrySet())
          if (e.getKey().startsWith("ref") && f.equals(e.getValue())) reference = true;
        if (!reference) names.add(f);
      }
    for (String name : names) {
      ImageView v = new ImageView(this);
      page.addView(v, -1, dp(160));
      int ticket = epoch;
      work(
          io,
          () -> {
            if (ticket != epoch) return;
            BitmapFactory.Options opt = new BitmapFactory.Options();
            opt.inSampleSize = 6;
            Bitmap img;
            if (b.bundled(name))
              try (InputStream in = b.openArt(name)) {
                img = BitmapFactory.decodeStream(in, null, opt);
              }
            else img = BitmapFactory.decodeFile(b.file(name).getPath(), opt);
            Bitmap thumb = img;
            ui(
                () -> {
                  if (ticket == epoch) v.setImageBitmap(thumb);
                });
          });
      if (name.startsWith("study-"))
        hint(Club.NAMES[name.charAt(6) - 48] + "   /   " + b.word(name.charAt(8) - 48)[3]);
      String links = "";
      for (int i = 0; i < 46; i++) if (name.equals(b.art(i))) links += b.id(i);
      hint(links.isEmpty() ? "未关联" : "已关联   " + links);
      pair(
          "关联到当前词",
          () -> {
            b.set(b.artKey(b.role(), current), name);
            edit();
          },
          "分享原图",
          () -> share(name));
      if (links.isEmpty() && !b.bundled(name) && !b.p.getAll().containsValue(name))
        btn(
            "删除原图",
            () ->
                confirm(
                    "永久删除这张未关联的插画？",
                    () -> {
                      b.file(name).delete();
                      gallery();
                    }));
      rule();
    }
  }

  void share(String name) {
    work(
        io,
        () -> {
          ContentValues cv = new ContentValues();
          cv.put("_display_name", "Glance-" + name + (name.equals("rain") ? ".png" : ""));
          cv.put("mime_type", b.bundled(name) ? "image/png" : "image/jpeg");
          Uri uri =
              getContentResolver()
                  .insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
          try (InputStream in = b.openArt(name);
              OutputStream out = getContentResolver().openOutputStream(uri)) {
            Provider.copy(in, out, 24000000);
          }
          ui(
              () ->
                  startActivity(
                      Intent.createChooser(
                          new Intent(Intent.ACTION_SEND)
                              .setType("image/*")
                              .putExtra(Intent.EXTRA_STREAM, uri)
                              .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                          "已存入相册 · 分享")));
        });
  }

  volatile boolean busy, stop;

  File sampleRef(String role) throws IOException {
    File f = new File(getCacheDir(), Club.sample(role, 2));
    try (InputStream in = b.openArt(f.getName());
        FileOutputStream out = new FileOutputStream(f)) {
      Provider.copy(in, out, 12000000);
    }
    return f;
  }

  void generate(List<Integer> list) {
    if (busy) {
      toast("已有生成任务");
      return;
    }
    String role = b.role();
    String ref = b.get("ref" + role, "");
    boolean useSample = ref.isEmpty() && Club.index(role) >= 0;
    new AlertDialog.Builder(this)
        .setTitle(role + "  ·  " + list.size() + " 张")
        .setItems(
            new String[] {"文生图", "图生图 · 上传角色参考图", "编辑角色与参考图"},
            (d, n) -> {
              if (n == 2) {
                roles();
                return;
              }
              String type = n == 0 ? "draw" : "edit";
              if (b.get(type + "url", "").isEmpty()) {
                provider(type);
                return;
              }
              if (n == 1 && ref.isEmpty() && !useSample) {
                toast("请先导入角色参考图");
                roles();
                return;
              }
              confirm(
                  "将向 "
                      + b.get(type + "url", "")
                      + " 发送角色设定、场景"
                      + (n == 1 ? (useSample ? "和内置单人海边样图" : "和参考图") : "")
                      + "，最多请求 "
                      + list.size()
                      + " 次，可能产生费用。成功后自动关联，原图保留在作品库。生成时请保持应用打开。",
                  () -> {
                    String prompt = b.get("prompt" + role, "简洁的水彩插画");
                    busy = true;
                    stop = false;
                    b.set("batch", "准备生成…");
                    go(2);
                    network.execute(
                        () -> {
                          int ok = 0, failed = 0;
                          String errors = "";
                          for (int i : list) {
                            if (stop || Thread.currentThread().isInterrupted()) break;
                            String[] a = b.word(i);
                            String scene = b.get("scene" + a[0], "");
                            if (scene.isEmpty()) scene = a[6] + "主题的日常场景";
                            try {
                              String name =
                                  api.draw(
                                      i,
                                      type,
                                      Club.format(prompt, scene, a[8], b.sessions(role)),
                                      a[6] + " · " + a[8],
                                      n == 1 ? (useSample ? sampleRef(role) : b.file(ref)) : null);
                              b.set(b.artKey(role, i), name);
                              ok++;
                            } catch (Exception e) {
                              failed++;
                              errors += a[0];
                              if (e.getMessage() != null && e.getMessage().startsWith("接口返回")) {
                                errors += " " + e.getMessage();
                                break;
                              }
                            }
                            b.set(
                                "batch",
                                "已处理 " + (ok + failed) + " / " + list.size() + "    失败 " + failed);
                            ui(
                                () -> {
                                  if (onWall) progress.setText(b.get("batch", ""));
                                });
                            if (failed >= 3) break;
                          }
                          b.set(
                              "batch",
                              "成功 "
                                  + ok
                                  + " 张"
                                  + (errors.isEmpty() ? "" : "   失败 " + errors)
                                  + (stop ? "   已停止" : ""));
                          busy = false;
                          ui(
                              () -> {
                                toast(b.get("batch", ""));
                                if (onWall) wall();
                              });
                        });
                  });
            })
        .show();
  }

  void companions() {
    reset("CLUB    /    日语学习社团");
    title("今天和谁一起学？");
    hint("学习记录共用，插画和熟悉度分别保存。");
    for (int j = 0; j < 3; j++) {
      String name = Club.NAMES[j];
      int sessions = b.sessions(name);
      gap();
      LinearLayout row = box(true);
      add(row);
      for (int k = 0; k < 3; k++) {
        int idx = k;
        ImageView img = new ImageView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(138), 1);
        params.setMargins(dp(2), 0, dp(2), 0);
        row.addView(img, params);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setContentDescription(name + " · " + b.word(k)[3]);
        img.setOnClickListener(
            v -> {
              b.set("role", name);
              current = idx;
              go(2);
            });
        int ticket = epoch;
        work(
            io,
            () -> {
              if (ticket != epoch) return;
              try (InputStream in = b.openArt(Club.sample(name, idx))) {
                BitmapFactory.Options opt = new BitmapFactory.Options();
                opt.inSampleSize = 2;
                Bitmap pic = BitmapFactory.decodeStream(in, null, opt);
                ui(
                    () -> {
                      if (ticket == epoch) img.setImageBitmap(pic);
                    });
              }
            });
      }
      text(name + "     /     " + Club.stage(sessions) + "   ·   " + sessions + " 组");
      hint(Club.MOTTOS[j]);
      button(
          name.equals(b.role()) ? "正在一起学习  ✓" : "选择" + name,
          name.equals(b.role()),
          () -> {
            b.set("role", name);
            go(tab);
          });
    }
    btn("自定义角色与参考图", this::roles);
  }

  void roles() {
    reset("CHARACTER");
    title("角色手帐");
    String role = b.role();
    hint(
        "当前角色    "
            + role
            + "   ·   "
            + (b.get("ref" + role, "").isEmpty()
                ? (Club.index(role) >= 0 ? "内置单人样图" : "无参考图")
                : "已有参考图"));
    for (String k : b.p.getAll().keySet())
      if (k.startsWith("prompt"))
        btn(
            k.substring(6),
            () -> {
              b.set("role", k.substring(6));
              roles();
            });
    EditText name = input("名字 · 换名字另存角色", role);
    EditText prompt = input("人物、画风与场景模板，可使用 {scene}", b.get("prompt" + role, "简洁的水彩插画"));
    gap();
    button(
        "保存并选用",
        true,
        () -> {
          if (val(name).isEmpty()) return;
          b.set("role", val(name));
          b.set("prompt" + val(name), val(prompt));
          roles();
        });
    btn("为当前已保存角色导入参考图", () -> pick(11));
    EditText json = input("粘贴新会话的角色 JSON", "");
    btn(
        "解析到上方，检查后保存",
        () -> {
          try {
            JSONObject o = new JSONObject(val(json));
            name.setText(o.getString("name"));
            prompt.setText(
                o.getString("prompt")
                    + "\n"
                    + o.optString("style")
                    + "\n"
                    + o.optString("sceneTemplate")
                    + "\nAvoid: "
                    + o.optString("negative"));
          } catch (Exception e) {
            toast("请只复制 JSON 对象");
          }
        });
  }

  void provider(String type) {
    if (busy) {
      toast("生成期间请勿更换接口");
      return;
    }
    reset("API    /    " + type);
    title(type.equals("chat") ? "语言模型" : type.equals("edit") ? "图生图" : "文生图");
    hint("OpenAI 兼容 · 完整 HTTPS 地址。仅使用信任的服务，密钥加密保存在本机。");
    String old = b.get(type + "url", "");
    EditText url = input("请求地址", old);
    url.setHint(
        "https://…/v1/"
            + (type.equals("chat")
                ? "chat/completions"
                : type.equals("edit") ? "images/edits" : "images/generations"));
    EditText model = input("模型名称", b.get(type + "model", ""));
    EditText token =
        input("API Key · " + (b.get(type + "secret", "").isEmpty() ? "未设置" : "已保存，留空沿用"), "");
    token.setInputType(129);
    EditText size = type.equals("chat") ? null : input("绘画尺寸（两种绘画共用）", b.get("size", "1024x1536"));
    gap();
    button(
        "保存接口",
        true,
        () -> {
          try {
            Provider.connect(val(url)).disconnect();
            if (val(model).isEmpty()) {
              toast("请填写模型名称");
              return;
            }
            if (!val(token).isEmpty()) api.save(type, val(token));
            else if (!old.equals(val(url))) b.set(type + "secret", "");
            b.set(type + "url", val(url));
            b.set(type + "model", val(model));
            if (size != null) b.set("size", val(size));
            go(4);
          } catch (Exception e) {
            toast("请检查 HTTPS 地址和设备密钥库");
          }
        });
    btn(
        "清除本接口密钥",
        () -> {
          b.set(type + "secret", "");
          provider(type);
        });
    hint("更换地址后需重新输入密钥。");
  }

  void settings() {
    reset("SETTINGS");
    title("我的手帐");
    hint("仅保存在本机    /    无需账号");
    gap();
    btn("学习伙伴    ·    " + b.role(), this::companions);
    btn("编辑角色与参考图", this::roles);
    btn("插画作品库", this::gallery);
    rule();
    text("自定义接口");
    btn("文生图    /    " + b.get("drawmodel", "未设置"), () -> provider("draw"));
    btn("图生图    /    " + b.get("editmodel", "未设置"), () -> provider("edit"));
    btn("语言模型    /    " + b.get("chatmodel", "未设置"), () -> provider("chat"));
    rule();
    int min = b.num("alarm", -1);
    btn(
        "每日提醒    " + (min < 0 ? "关闭" : String.format(Locale.ROOT, "%02d:%02d", min / 60, min % 60)),
        () -> {
          permission();
          new TimePickerDialog(
                  this,
                  (v, h, m) -> {
                    b.put("alarm", 60 * h + m);
                    Reminder.schedule(this);
                    settings();
                  },
                  20,
                  0,
                  true)
              .show();
        });
    if (min >= 0)
      btn(
          "关闭提醒",
          () -> {
            b.put("alarm", -1);
            Reminder.schedule(this);
            settings();
          });
    hint("系统可能延迟提醒。手机重启后请打开应用并重新启用轮换。");
    rule();
    text("学习记录与例句");
    hint("包含进度、范围、例句和绘画场景，不含密钥、角色与图片。");
    pair("导出备份", () -> export(false), "合并导入", () -> confirm("同名记录将被导入内容覆盖。", () -> pick(12)));
  }

  void pick(int code) {
    startActivityForResult(
        new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(code == 12 ? "application/json" : "image/*"),
        code);
  }

  void export(boolean pic) {
    startActivityForResult(
        new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .setType(pic ? "image/jpeg" : "application/json")
            .putExtra(
                Intent.EXTRA_TITLE,
                pic ? "Glance-" + b.id(current) + ".jpg" : "Glance-" + b.day() + ".json"),
        pic ? 13 : 14);
  }

  boolean number(String k) {
    return k.matches("(hits|attempts|stamp)\\d{4}-\\d{2}-\\d{2}|retry[ぁ-ん]")
        || k.matches("sessions:.{1,64}")
        || k.equals("days")
        || k.matches("(seen|score)[ぁ-ん]");
  }

  boolean field(String k) {
    return number(k) || k.matches("scope|review|new|done|(first|jp|cn|scene)[ぁ-ん]");
  }

  protected void onActivityResult(int code, int status, Intent data) {
    super.onActivityResult(code, status, data);
    if (status != RESULT_OK || data == null) return;
    Uri uri = data.getData();
    int i = current;
    String role = b.role();
    work(
        io,
        () -> {
          if (code >= 13) {
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
              if (code == 13) {
                Bitmap bmp = b.render(i, 1440);
                bmp.compress(Bitmap.CompressFormat.JPEG, 96, out);
                bmp.recycle();
              } else {
                JSONObject o = new JSONObject().put("format", "glance1");
                for (Map.Entry<String, ?> e : b.p.getAll().entrySet())
                  if (field(e.getKey())) o.put(e.getKey(), e.getValue());
                out.write(o.toString(2).getBytes("UTF-8"));
              }
            }
            ui(() -> toast("已导出"));
            return;
          }
          try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (code == 12) {
              ByteArrayOutputStream buf = new ByteArrayOutputStream();
              Provider.copy(in, buf, 1000000);
              JSONObject o = new JSONObject(buf.toString("UTF-8"));
              if (!o.getString("format").equals("glance1")) throw new IOException();
              SharedPreferences.Editor ed = b.p.edit();
              for (Iterator<String> it = o.keys(); it.hasNext(); ) {
                String k = it.next();
                if (!field(k)) continue;
                if (number(k)) {
                  int n = o.getInt(k);
                  if (n < 0
                      || n
                          > (k.startsWith("retry")
                              ? 2
                              : k.startsWith("stamp") ? 1 : k.startsWith("score") ? 100 : 10000000))
                    throw new IOException();
                  ed.putInt(k, n);
                } else {
                  String v = o.getString(k);
                  if (v.length() > 2000) throw new IOException();
                  if (k.equals("scope")) {
                    String clean = "";
                    for (int j = 0; j < 46; j++) if (v.contains(b.id(j))) clean += b.id(j);
                    if (clean.isEmpty()) throw new IOException();
                    v = clean;
                  }
                  ed.putString(k, v);
                }
              }
              ed.remove("pendingReview").remove("pendingNew").apply();
              ui(
                  () -> {
                    toast("导入完成");
                    go(0);
                  });
            } else {
              File tmp = File.createTempFile("pick", "tmp", getCacheDir());
              try {
                try (OutputStream out = new FileOutputStream(tmp)) {
                  Provider.copy(in, out, 32000000);
                }
                String name = api.store(tmp);
                b.set(code == 10 ? b.artKey(role, i) : "ref" + role, name);
                ui(
                    () -> {
                      if (code == 10) edit();
                      else roles();
                    });
              } finally {
                tmp.delete();
              }
            }
          }
        });
  }
}
