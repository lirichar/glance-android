package ink.glance.study;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.text.Normalizer;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public class Main extends Activity {
  Book b;
  KanaPage kanaPage;
  Runnable backPage;
  Provider api;
  LinearLayout page, nav;
  ScrollView scroll;
  Pronunciation voice;
  int tab, current;
  volatile int epoch;
  boolean onWall, primary;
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

  android.graphics.drawable.Drawable actionBackground(boolean black) {
    return new android.graphics.drawable.RippleDrawable(
        android.content.res.ColorStateList.valueOf(black ? 0x40ffffff : 0x16000000),
        paper(black ? INK : WHITE, black ? INK : 0xffdedede),
        null);
  }

  TextView action(String s, boolean black, Runnable r) {
    TextView v = label(s, 15, black ? WHITE : INK);
    v.setBackground(actionBackground(black));
    v.setGravity(Gravity.CENTER);
    v.setMinHeight(dp(48));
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
    e.setContentDescription(name);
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
    if (onWall) wallOffset = scroll.getScrollY();
    previewView = null;
    artTicket++;
    primary = false;
    backPage = null;
    if (voice != null) voice.stop();
    onWall = false;
    epoch++;
    page.removeAllViews();
    if (!section.startsWith("CANVAS")) scroll.scrollTo(0, 0);
    nav.setVisibility(quiz ? View.GONE : View.VISIBLE);
    if (quiz) {
      LinearLayout top = box(true);
      top.setGravity(Gravity.CENTER_VERTICAL);
      TextView close = label("×", 28, INK);
      close.setContentDescription("退出练习");
      close.setGravity(Gravity.CENTER);
      close.setOnClickListener(v -> onBackPressed());
      top.addView(close, dp(48), dp(48));
      TextView caption = label(section, 15, INK);
      caption.setGravity(Gravity.CENTER);
      top.addView(caption, new LinearLayout.LayoutParams(0, -2, 1));
      top.addView(new View(this), dp(48), dp(48));
      add(top);
      return;
    }
    nav.removeAllViews();
    String[] names = {"今日", "课程", "壁纸", "我的"};
    int[] destinations = {0, 1, 2, 4};
    for (int j = 0; j < names.length; j++) {
      int i = destinations[j];
      boolean active = tab == i || tab == 3 && i == 1;
      int color = active ? INK : 0xff777777;
      TextView item = label(names[j], 12, color);
      item.setGravity(Gravity.CENTER);
      item.setMinHeight(dp(52));
      item.setCompoundDrawables(
          null, new InkIcon(i == 1 ? 3 : i, color, dp(22), active), null, null);
      item.setCompoundDrawablePadding(dp(4));
      item.setSelected(active);
      if (active) item.setTypeface(Typeface.DEFAULT_BOLD);
      item.setOnClickListener(
          v -> {
            if (quiz) {
              confirm("退出本组？已答题目的成绩会保留。", () -> go(i));
              return;
            }
            go(i);
          });
      cell(nav, item);
    }
    LinearLayout mast = box(true);
    mast.setGravity(Gravity.CENTER_VERTICAL);
    TextView brand = label("一 瞥", 15, INK);
    brand.setTypeface(Typeface.SERIF, Typeface.BOLD);
    mast.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
    TextView marker = label(section, 11, MUTE);
    marker.setTypeface(Typeface.MONOSPACE);
    modeMarker = marker;
    mast.addView(marker);
    add(mast);
    space(4);
    hairline();
    space(8);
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
    kanaPage = new KanaPage(this);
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
    wallOffset = state == null ? 0 : state.getInt("wallOffset", 0);
    scroll = new ScrollView(this);
    page = box(false);
    page.setPadding(dp(21), dp(18), dp(21), dp(26));
    scroll.addView(page);
    root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    nav = box(true);
    View divider = new View(this);
    divider.setBackgroundColor(0xffe4e4e4);
    root.addView(divider, -1, 1);
    nav.setPadding(dp(6), 0, dp(6), dp(1));
    root.addView(nav, -1, -2);
    setContentView(root);
    voice = new Pronunciation(this);
    current = b.num("last", 0);
    if (!b.range("scope").contains(current)) current = b.range("scope").get(0);
    Reminder.schedule(this);
    if (state != null
        && state.getBoolean("wall")
        && b.courseId.equals(state.getString("courseId"))) {
      int saved = state.getInt("word", current);
      if (saved >= 0 && saved < b.words.size()) current = saved;
      go(2);
    } else if (b.vocab() && b.num("openLibraryPage", -1) >= 0) {
      tab = 3;
      Courses courses = new Courses(this);
      courses.page = b.num("openLibraryPage", 0);
      courses.library();
    } else go(b.p.getBoolean("openCourse", false) ? 1 : 0);
    b.p.edit().remove("openCourse").remove("openLibraryPage").apply();
  }

  protected void onSaveInstanceState(Bundle state) {
    super.onSaveInstanceState(state);
    state.putInt("wallOffset", onWall ? scroll.getScrollY() : wallOffset);
    state.putBoolean("wall", onWall);
    state.putString("courseId", b.courseId);
    state.putInt("word", current);
  }

  protected void onDestroy() {
    if (voice != null) voice.dispose();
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
    } else if (backPage != null) backPage.run();
    else if (!primary) go(tab);
    else if (tab != 0) go(0);
    else super.onBackPressed();
  }

  protected void onStop() {
    if (voice != null) voice.stop();
    FixedAlbum.sync(this, false);
    super.onStop();
  }

  int seen(int i) {
    return b.num("seen" + b.id(i), 0);
  }

  List<Integer> candidates(boolean old) {
    return candidates(old, false);
  }

  List<Integer> candidates(boolean old, boolean early) {
    List<Integer> list = b.range("scope");
    list.removeIf(
        i -> old ? seen(i) == 0 || b.get("first" + b.id(i), "").equals(b.day()) : seen(i) > 0);
    if (old) {
      Collections.shuffle(list);
      int today = (int) java.time.LocalDate.now().toEpochDay();
      list.removeIf(i -> !Kana.scheduled(b.due(i), today, early));
      list.sort(
          Comparator.<Integer>comparingInt(i -> b.num("retry" + b.id(i), 0) > 0 ? 0 : 1)
              .thenComparingInt(i -> b.due(i))
              .thenComparingInt(i -> b.level(i)));
    }
    return list;
  }

  boolean done(boolean old) {
    return b.day().equals(b.get(old ? "review" : "new", ""));
  }

  InkIcon icon(int kind, int color, int size) {
    return new InkIcon(kind, color, dp(size), false);
  }

  void space(int h) {
    page.addView(new View(this), -1, dp(h));
  }

  void hairline() {
    View v = new View(this);
    v.setBackgroundColor(0xffe9e9e9);
    page.addView(v, -1, 1);
  }

  TextView heading(String name, String note, Runnable r) {
    LinearLayout row = box(true);
    row.setGravity(Gravity.CENTER_VERTICAL);
    add(row);
    TextView title = label(name, 19, INK);
    title.setTypeface(Typeface.DEFAULT_BOLD);
    row.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
    TextView info = label(note, 13, MUTE);
    if (r != null) {
      info.setCompoundDrawables(null, null, icon(5, MUTE, 15), null);
      row.setOnClickListener(v -> r.run());
      row.setMinimumHeight(dp(48));
    }
    row.addView(info);
    return title;
  }

  void entry(int symbol, String title, String value, Runnable r) {
    LinearLayout row = box(true);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setMinimumHeight(dp(52));
    row.setOnClickListener(v -> r.run());
    row.setBackground(
        new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x16000000), null, paper(WHITE, WHITE)));
    TextView name = label(title, 15, INK);
    name.setCompoundDrawables(icon(symbol, INK, 20), null, null, null);
    name.setCompoundDrawablePadding(dp(13));
    row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
    TextView info = label(value, 13, MUTE);
    info.setSingleLine();
    info.setMaxWidth(dp(136));
    info.setEllipsize(android.text.TextUtils.TruncateAt.END);
    info.setCompoundDrawables(null, null, icon(5, MUTE, 16), null);
    info.setCompoundDrawablePadding(dp(6));
    row.addView(info);
    add(row);
    hairline();
  }

  // Keep the existing controls alive so expanding a group never rebuilds the page.
  void fold(int first, String name) {
    LinearLayout content = box(false);
    while (page.getChildCount() > first) {
      View child = page.getChildAt(first);
      page.removeViewAt(first);
      content.addView(child);
    }
    content.setVisibility(View.GONE);
    TextView toggle = label(name + "    ＋", 16, INK);
    toggle.setGravity(Gravity.CENTER_VERTICAL);
    toggle.setMinHeight(dp(54));
    toggle.setOnClickListener(
        v -> {
          boolean open = content.getVisibility() != View.VISIBLE;
          content.setVisibility(open ? View.VISIBLE : View.GONE);
          toggle.setText(name + (open ? "    −" : "    ＋"));
          if (open)
            toggle.post(
                () -> {
                  int bottom = content.getBottom() - scroll.getScrollY();
                  if (bottom > scroll.getHeight())
                    scroll.smoothScrollTo(
                        0,
                        Math.min(
                            toggle.getTop(), content.getBottom() - scroll.getHeight() + dp(12)));
                });
        });
    add(toggle);
    add(content);
    hairline();
  }

  void meter(int value, int max) {
    ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    bar.setMax(max);
    bar.setProgress(value);
    bar.setProgressTintList(android.content.res.ColorStateList.valueOf(INK));
    bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffeaeaea));
    page.addView(bar, -1, dp(9));
  }

  void portrait(FrameLayout parent, int i, boolean avatar) {
    portrait(parent, i, avatar, avatar ? 4 : 2);
  }

  void portrait(FrameLayout parent, int i, boolean avatar, int sample) {
    String role = b.role(), source = b.art(i);
    if (!avatar && source.isEmpty()) return;
    if (avatar) {
      source = b.get("ref" + role, "");
      if (source.isEmpty()) source = Club.sample(role, 0);
    }
    if (source.isEmpty()) return;
    final String art = source;
    int ticket = epoch;
    ImageView photo =
        new ImageView(this) {
          protected void onDraw(Canvas c) {
            if (getDrawable() == null) return;
            int w = getWidth(), h = getHeight();
            float scale =
                Math.max(
                    (float) w / getDrawable().getIntrinsicWidth(),
                    (float) h / getDrawable().getIntrinsicHeight());
            float height = getDrawable().getIntrinsicHeight() * scale;
            Matrix matrix = new Matrix();
            matrix.setScale(scale, scale);
            matrix.postTranslate(
                (w - scale * getDrawable().getIntrinsicWidth()) / 2,
                Math.max(h - height, Math.min(0, h * .46f - height * .295f)));
            c.save();
            c.concat(matrix);
            getDrawable()
                .setBounds(
                    0, 0, getDrawable().getIntrinsicWidth(), getDrawable().getIntrinsicHeight());
            getDrawable().draw(c);
            c.restore();
          }
        };
    ColorMatrix mono = new ColorMatrix();
    mono.setSaturation(0);
    photo.setColorFilter(new ColorMatrixColorFilter(mono));
    parent.addView(photo, new FrameLayout.LayoutParams(-1, -1));
    work(
        io,
        () -> {
          if (ticket != epoch) return;
          try (InputStream in = b.openArt(art)) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            Bitmap pic = BitmapFactory.decodeStream(in, null, options);
            ui(
                () -> {
                  if (ticket == epoch) photo.setImageBitmap(pic);
                  else if (pic != null) pic.recycle();
                });
          }
        });
  }

  void feature(String[] a) {
    FrameLayout sheet = new FrameLayout(this);
    sheet.setBackground(paper(0xfff6f6f6, 0xffeeeeee));
    sheet.setClipToOutline(true);
    page.addView(sheet, -1, dp(getResources().getConfiguration().screenHeightDp < 800 ? 162 : 188));
    FrameLayout scene = new FrameLayout(this);
    sheet.addView(scene, new FrameLayout.LayoutParams(-1, -1));
    portrait(scene, current, b.art(current).isEmpty());
    View wash = new View(this);
    wash.setBackground(
        new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[] {0xfff6f6f6, 0xf8f6f6f6, 0x22f6f6f6, 0x00f6f6f6, 0x00f6f6f6}));
    scene.addView(wash, -1, -1);
    scene.setTranslationX(dp(56));
    View grain =
        new View(this) {
          final Paint pen = new Paint(3);

          protected void onDraw(Canvas c) {
            pen.setColor(0x1c000000);
            for (int x = dp(6); x < getWidth() * .38f; x += dp(10))
              for (int y = dp(6); y < getHeight(); y += dp(10))
                c.drawCircle(x, y, dp(1) * .62f, pen);
          }
        };
    sheet.addView(grain, -1, -1);
    LinearLayout left = box(false);
    left.setGravity(Gravity.CENTER_VERTICAL);
    left.setPadding(dp(19), 0, 0, 0);
    TextView num = label(String.format(Locale.ROOT, "NO. %02d   /   46", current + 1), 11, MUTE);
    num.setTypeface(Typeface.MONOSPACE);
    left.addView(num);
    TextView glyph = label(a[0], 70, INK);
    glyph.setTypeface(Typeface.SERIF);
    glyph.setPadding(0, 0, 0, 0);
    left.addView(glyph);
    TextView sounds = label(a[1] + "    /    " + a[2], 18, INK);
    sounds.setCompoundDrawables(null, null, icon(6, INK, 18), null);
    sounds.setCompoundDrawablePadding(dp(12));
    left.addView(sounds, new LinearLayout.LayoutParams(-2, -2));
    sheet.addView(left, -1, -1);
    sheet.setContentDescription(a[0] + "，点按听发音");
    sheet.setOnClickListener(v -> voice.play(current, 0));
  }

  void companionLink() {
    LinearLayout row = box(true);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setMinimumHeight(dp(66));
    FrameLayout avatar = new FrameLayout(this);
    GradientDrawable circle = paper(0xffeeeeee, WHITE);
    circle.setShape(GradientDrawable.OVAL);
    avatar.setBackground(circle);
    avatar.setClipToOutline(true);
    portrait(avatar, current, true);
    row.addView(avatar, dp(44), dp(44));
    TextView name = label(b.role() + "   ·   " + Club.stage(b.sessions(b.role())), 16, INK);
    name.setPadding(dp(12), 0, 0, 0);
    row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
    TextView link = label("切换伙伴", 13, MUTE);
    link.setCompoundDrawables(null, null, icon(5, MUTE, 15), null);
    row.addView(link);
    row.setOnClickListener(v -> companions());
    add(row);
  }

  void home() {
    reset(b.day().replace("-", "  .  "));
    if (!b.range("scope").contains(current)) current = b.range("scope").get(0);
    primary = true;
    heading(
            "今天",
            (b.day().equals(b.get("done", "")) ? "已打卡   ·   " : "")
                + "累计 "
                + b.num("days", 0)
                + " 天",
            this::history)
        .setTextSize(28);
    space(10);
    tasks();
    space(20);
    hairline();
    space(8);
    heading(
        b.vocab() ? b.title() : "今日一词",
        "换一词",
        () -> {
          List<Integer> list = b.range("scope");
          current = list.get((list.indexOf(current) + 1) % list.size());
          home();
        });
    String[] a = b.word(current);
    if (b.vocab()) new WordQuiz(this).feature(current);
    else feature(a);
    space(6);
    heading(a[3] + (a[3].equals(a[6]) ? "" : "  ·  " + a[6]), "听单词", () -> voice.play(current, 4));
    if (!b.reading(current).isEmpty()) hint(b.reading(current));
    TextView sentence = label(a[7], 16, INK);
    sentence.setCompoundDrawables(null, null, icon(6, INK, 18), null);
    sentence.setMinHeight(dp(44));
    sentence.setOnClickListener(v -> voice.play(current, 7));
    sentence.setContentDescription(a[7] + "，点按听例句");
    if (!a[7].isEmpty()) add(sentence);
    if (!a[8].isEmpty()) hint(a[8]);
    entry(2, "预览这张锁屏", "", () -> openWall(current));
  }

  void openWall(int i) {
    current = i;
    wallOffset = 0;
    go(2);
  }

  String scopeKey() {
    if (b.vocab()) return b.get("scope", b.all());
    StringBuilder result = new StringBuilder();
    for (int i : b.range("scope")) result.append(b.id(i));
    return result.toString();
  }

  Lesson pending(boolean old) {
    return Lesson.read(b, scopeKey(), old);
  }

  void checkpoint() {
    if (mode >= 0) return;
    String key = mode == -2 ? "pendingReview" : "pendingNew";
    b.p.edit().putString(b.key(key), lesson.save(b)).remove(b.key(key) + "Step").apply();
  }

  List<Integer> mistakes() {
    List<Integer> wrong = new ArrayList<>();
    for (int j : b.range("scope")) if (b.num("retry" + b.id(j), 0) > 0) wrong.add(j);
    Collections.shuffle(wrong);
    wrong.sort((x, y) -> b.level(x) - b.level(y));
    return wrong;
  }

  void notebook() {
    if (b.vocab()) {
      new Courses(this).mistakes();
      return;
    }
    reset("REVIEW");
    title("错题本");
    List<Integer> wrong = mistakes();
    hint("当前范围有 " + wrong.size() + " 个易错假名。对应方向跨天到期答对两次后移出。");
    if (wrong.isEmpty()) {
      btn("返回课程", this::study);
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
      hint(
          Memory.LABEL[b.nextSkill(j, true)]
              + "   ·   "
              + b.card(j, b.nextSkill(j, true)).status(b.today()));
      pair("▷ 听单词", () -> voice.play(j, 4), "▷ 听例句", () -> voice.play(j, 7));
    }
  }

  void tasks() {
    boolean first = true;
    boolean reviewFirst =
        pending(true) != null
            || (pending(false) == null && !done(true) && !candidates(true).isEmpty());
    for (boolean old : new boolean[] {reviewFirst, !reviewFirst}) {
      Lesson saved = pending(old);
      List<Integer> available = candidates(old);
      if (saved == null && (done(old) || available.isEmpty())) continue;
      List<Integer> targets = saved == null ? available : saved.questions;
      int count = Math.min(old && !b.vocab() ? ReviewPlan.LIMIT : 5, targets.size());
      StringBuilder sample = new StringBuilder();
      for (int j = 0; j < count; j++) sample.append(b.id(targets.get(j)));
      String name = (saved == null ? "" : "继续") + (old ? "到期复习" : b.vocab() ? "学习新词" : "假名新课");
      String note =
          saved != null
              ? saved.basePosition() + " / " + saved.baseCount() + " 题已答"
              : old || b.vocab() ? count + " 个" : sample.toString();
      TextView task = action(name + "      " + note, first, () -> start(old));
      task.setTextSize(17);
      task.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
      task.setMinHeight(dp(first ? 72 : 56));
      task.setPadding(dp(20), dp(12), dp(16), dp(12));
      task.setCompoundDrawables(null, null, icon(5, task.getCurrentTextColor(), 20), null);
      add(task);
      space(8);
      first = false;
    }
    if (first) {
      if (b.day().equals(b.get("done", ""))) entry(1, "今日已完成", "自由练习", () -> go(1));
      else entry(3, b.vocab() ? "选择新词" : "选择新假名", "调整范围", () -> go(3));
    }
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
    btn("返回课程", this::study);
  }

  void study() {
    if (b.vocab()) {
      new Courses(this).study();
      return;
    }
    reset("课程");
    primary = true;
    int known = 0, introduced = 0;
    for (int i = 0; i < b.words.size(); i++) {
      if (seen(i) > 0) introduced++;
      if (b.solid(i) == 6) known++;
    }
    heading("五十音", "学习记录", this::history).setTextSize(28);
    space(12);
    heading("已学 " + introduced + " / 46", "已掌握 " + known + " 个", null);
    meter(introduced, 46);
    space(12);
    String range = scopeKey();
    entry(3, "切换课程", "课程包与个人词库", () -> new Courses(this).open());
    entry(3, "词库与学习范围", range.length() <= 8 ? range : range.length() + " 个假名", () -> go(3));
    entry(3, "假名手册", "查字 · 描写", kanaPage::chart);
    entry(8, "错题本", mistakes().size() + " 个", this::notebook);
    space(16);
    heading("自由练习", "", null);
    if (pending(false) != null || !candidates(false).isEmpty())
      entry(1, pending(false) != null ? "继续新课" : "学习新假名", "每组最多 5 个", () -> start(false));
    if (pending(true) != null
        || !candidates(true).isEmpty()
        || (!done(true) && !candidates(true, true).isEmpty()))
      entry(
          1,
          pending(true) != null ? "继续复习" : candidates(true).isEmpty() ? "提前复习" : "到期复习",
          "",
          () -> start(true));
    if (candidates(false).isEmpty() && pending(false) == null && pending(true) == null) {
      for (String row : Kana.ROWS) {
        StringBuilder next = new StringBuilder();
        for (char k : row.toCharArray())
          if (k != ' ' && seen(Kana.ORDER.indexOf(k)) == 0) next.append(k);
        if (next.length() > 0) {
          btn(
              "扩大学习范围    ＋    " + next,
              () -> {
                b.set("scope", scopeKey() + next);
                study();
              });
          break;
        }
      }
    }
    List<Integer> weak = b.range("scope");
    weak.removeIf(i -> seen(i) == 0 || b.solid(i) == 6 || b.due(i) > b.today());
    if (!weak.isEmpty())
      entry(
          1,
          "优先练薄弱项",
          weak.size() + " 个",
          () -> {
            Collections.shuffle(weak);
            weak.sort((x, y) -> Integer.compare(b.weakness(y), b.weakness(x)));
            begin(weak, 10);
          });
    entry(2, "场景回忆", "看图想词", () -> new Scenes(this).open());
    entry(6, "专项练习", "听辨 · 配对 · 拼写", this::specialties);
  }

  void specialties() {
    int[] modes = {5, 8, 0, 7, 2, 9, 6, 1, 3};
    String[] labels = new String[modes.length];
    for (int n = 0; n < modes.length; n++) labels[n] = Memory.LABEL[modes[n]];
    new AlertDialog.Builder(this)
        .setTitle("选择练习方式")
        .setItems(
            labels,
            (d, index) -> {
              List<Integer> list = b.range("scope");
              Collections.shuffle(list);
              begin(list, modes[index]);
            })
        .show();
  }

  Lesson lesson;
  int mode, activeMode;
  boolean quiz, accepting;
  TextView instruction;

  void start(boolean old) {
    Lesson saved = pending(old);
    if (saved != null) {
      tab = 1;
      lesson = saved;
      mode = old ? -2 : -1;
      quiz = true;
      question();
      return;
    }
    List<Integer> list = candidates(old);
    if (old && !done(old) && list.isEmpty()) list = candidates(true, true);
    if (done(old) && list.isEmpty()) {
      toast("本组已完成");
      return;
    }
    if (list.isEmpty()) {
      toast(old ? "明天可复习今天学过的词" : "请在课程中扩大学习范围");
      return;
    }
    tab = 1;
    begin(list, old ? -2 : -1);
  }

  void begin(List<Integer> list, int m) {
    if (list.isEmpty()) return;
    mode = m;
    lesson = Lesson.create(b, scopeKey(), list, m);
    checkpoint();
    quiz = true;
    question();
  }

  void question() {
    Lesson.Task t = lesson.task();
    if (mode == Scenes.MODE) {
      new Scenes(this).ask(t);
      return;
    }
    if (b.vocab()) {
      new WordQuiz(this).ask(t);
      return;
    }
    if (t.introduce) teach(lesson.questions.indexOf(t.i));
    else askAs(t.i, t.skill);
  }

  void teach(int index) {
    int i = lesson.questions.get(index);
    String[] w = b.word(i);
    reset("认识假名    " + (index + 1) + " / " + lesson.questions.size());
    meter(lesson.basePosition(), lesson.baseCount());
    space(22);
    kanaPage.card(i);
    space(18);
    heading(w[3] + (w[3].equals(w[6]) ? "" : "  ·  " + w[6]), "听单词", () -> voice.play(i, 4));
    hint(w[4] + "    /    " + b.kana(i) + "    /    " + w[5]);
    space(24);
    boolean another = index % 2 == 0 && index + 1 < lesson.questions.size();
    button(
        another ? "下一个假名" : "开始答题",
        true,
        () -> {
          if (another) teach(index + 1);
          else {
            lesson.task().introduce = false;
            checkpoint();
            question();
          }
        });
    if (!lesson.quiet) voice.play(i, 0);
  }

  void askAs(int i, int m) {
    Lesson.Task t = lesson.task();
    int pos = lesson.basePosition();
    activeMode = m;
    accepting = true;
    String[] a = b.word(i);
    reset(
        t.recall
            ? "隔题回想"
            : (mode == -1 ? "新课" : mode == -2 ? "复习" : "专项")
                + "    "
                + (pos + 1)
                + " / "
                + lesson.baseCount());
    meter(pos, lesson.baseCount());
    space(m == 6 ? 6 : 22);
    TextView prompt =
        label(
            new String[] {
                  "选择对应的读音",
                  "听读音，选择单词",
                  "选择对应的片假名",
                  "选择中文意思",
                  "",
                  "听读音，选择平假名",
                  "拼出罗马音",
                  "选择对应的读音",
                  "听读音，选择片假名",
                  "选择对应的平假名"
                }
                [m],
            18,
            INK);
    instruction = prompt;
    prompt.setGravity(Gravity.CENTER);
    add(prompt);
    if (m != 6) gap();
    if (m == 1 || m == 5 || m == 8) {
      int sound = m == 1 ? 4 : 0;
      TextView play = action("▷   再听一遍", true, () -> voice.play(i, sound));
      play.setMinHeight(dp(92));
      add(play);
      voice.play(i, sound);

    } else {
      TextView q =
          label(
              m == 3
                  ? a[3]
                  : a[m == 7 || m == 9 || (m == 6 && lesson.questions.indexOf(i) % 2 == 1) ? 1 : 0],
              m == 3 ? 42 : m == 6 ? 60 : 70,
              INK);
      q.setGravity(Gravity.CENTER);
      q.setTypeface(Typeface.SERIF);
      add(q);
    }
    if (m == 6) {
      spelling(i);
      return;
    }
    gap();
    int col = Memory.COLUMN[m];
    int mistake = Memory.core(m) ? b.card(i, m).wrong : -1;
    List<Integer> ids = Kana.choices(b.words, b.range("scope"), i, m, new Random(), mistake);
    if (t.slot >= 0 && t.slot < ids.size() && ids.get(t.slot) == i && ids.size() > 1)
      Collections.swap(ids, t.slot, (t.slot + 1) % ids.size());
    t.slot = ids.indexOf(i);
    if (Memory.audioChoice(m)) {
      int[] picked = {-1};
      TextView[] sounds = new TextView[ids.size()];
      TextView choose =
          action(
              "确认选择",
              true,
              () -> {
                int j = picked[0];
                if (j >= 0) answer(i, j == i, m, b.word(j)[2]);
              });
      choose.setEnabled(false);
      choose.setAlpha(.4f);
      LinearLayout line = null;
      for (int n = 0; n < ids.size(); n++) {
        if (n % 2 == 0) {
          line = box(true);
          add(line);
        }
        int j = ids.get(n);
        String mark = String.valueOf((char) ('A' + n));
        TextView listen =
            action(
                "▷   " + mark,
                false,
                () -> {
                  voice.play(j, 0);
                  picked[0] = j;
                  for (TextView v : sounds) {
                    boolean selected = (int) v.getTag() == j;
                    v.setBackground(paper(selected ? INK : WHITE, selected ? INK : 0xffdedede));
                    v.setTextColor(selected ? WHITE : INK);
                    v.setSelected(selected);
                  }
                  choose.setAlpha(1f);
                  choose.setEnabled(true);
                  choose.setText("确认选择 " + mark);
                });
        sounds[n] = listen;
        listen.setTag(j);
        listen.setMinHeight(dp(66));
        cell(line, listen);
      }
      gap();
      add(choose);
      help(i, m);
      return;
    }
    LinearLayout row = null;
    for (int n = 0; n < ids.size(); n++) {
      if (n % 2 == 0) {
        row = box(true);
        add(row);
      }
      int j = ids.get(n);
      String chosen = b.word(j)[col];
      TextView option = action(chosen, false, () -> answer(i, j == i, m, chosen));
      option.setTextSize(m == 3 || m == 1 ? 19 : 25);
      option.setMinHeight(dp(74));
      cell(row, option);
    }
    space(10);
    help(i, m);
  }

  // The specialty picker is a dialog. It can still own window focus when the field is added.
  final class RomajiInput extends EditText {
    private boolean requested;

    RomajiInput() {
      super(Main.this);
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
      super.onWindowFocusChanged(focused);
      if (focused && !requested) post(this::openOnce);
    }

    void openOnce() {
      if (requested || !isAttachedToWindow() || !hasWindowFocus() || !hasFocus() || !accepting)
        return;
      requested = true;
      if (Build.VERSION.SDK_INT >= 30 && getWindowInsetsController() != null)
        getWindowInsetsController().show(WindowInsets.Type.ime());
      else
        getSystemService(InputMethodManager.class)
            .showSoftInput(this, InputMethodManager.SHOW_IMPLICIT);
    }
  }

  void spelling(int i) {
    int ticket = epoch;
    RomajiInput field = new RomajiInput();
    field.setTag("romaji");
    field.setSingleLine(true);
    // Sogou on Samsung ignores FORCE_ASCII alone. Use its Latin layout without autofill.
    field.setInputType(
        InputType.TYPE_CLASS_TEXT
            | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    field.setImeHintLocales(new LocaleList(Locale.US));
    field.setImeOptions(
        EditorInfo.IME_ACTION_DONE
            | EditorInfo.IME_FLAG_FORCE_ASCII
            | EditorInfo.IME_FLAG_NO_EXTRACT_UI
            | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
    field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
    field.setTextSize(23);
    field.setTextColor(INK);
    field.setHintTextColor(MUTE);
    field.setGravity(Gravity.CENTER);
    field.setHint("输入罗马音");
    field.setBackground(paper(0xfffafafa, 0xffdedede));
    field.setMinHeight(dp(54));
    field.setPadding(dp(12), 0, dp(12), 0);
    add(field);
    InputMethodManager keyboard = getSystemService(InputMethodManager.class);
    Runnable submit =
        () -> {
          if (!accepting || ticket != epoch) return;
          String guess =
              Normalizer.normalize(val(field), Normalizer.Form.NFKC)
                  .trim()
                  .toLowerCase(Locale.ROOT);
          if (!guess.matches("[a-z]+")) {
            instruction.setText(guess.isEmpty() ? "请输入罗马音" : "请用英文字母输入");
            field.requestFocus();
            field.selectAll();
            return;
          }
          boolean correct = Kana.matches(b.word(i)[2], guess) || (i == 44 && guess.equals("wo"));
          boolean more =
              lesson.position + 1 < lesson.tasks.size()
                  && lesson.tasks.get(lesson.position + 1).skill == 6;
          if (!correct || !more) keyboard.hideSoftInputFromWindow(field.getWindowToken(), 0);
          answer(i, correct, 6, guess);
        };
    field.setOnEditorActionListener(
        (v, action, event) -> {
          if (action == EditorInfo.IME_ACTION_DONE
              || action == EditorInfo.IME_ACTION_GO
              || (event != null
                  && (event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                      || event.getKeyCode() == KeyEvent.KEYCODE_NUMPAD_ENTER))) {
            if (event == null
                || (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0))
              submit.run();
            return true;
          }
          return false;
        });
    space(10);
    LinearLayout row = box(true);
    add(row);
    cell(
        row,
        action(
            "想不起来",
            false,
            () -> {
              keyboard.hideSoftInputFromWindow(field.getWindowToken(), 0);
              answer(i, false, 6, "");
            }));
    cell(row, action("确认", true, submit));
    field.requestFocus();
    field.post(field::openOnce);
  }

  void help(int i, int m) {
    LinearLayout line = box(true);
    add(line);
    if (Memory.sameSound(m) || m == 1) {
      TextView mute = label("不方便听音", 14, MUTE);
      mute.setOnClickListener(
          v -> {
            lesson.mute();
            checkpoint();
            question();
          });
      mute.setMinHeight(dp(48));
      mute.setGravity(Gravity.CENTER);
      cell(line, mute);
    }
    TextView skip = label("想不起来", 14, MUTE);
    skip.setMinHeight(dp(48));
    skip.setGravity(Gravity.CENTER);
    skip.setOnClickListener(v -> answer(i, false, m, ""));
    cell(line, skip);
  }

  void answer(int i, boolean correct, int m, String chosen) {
    String k = b.id(i);
    if (!quiz || !accepting || lesson.ended() || lesson.task().i != i || m != activeMode) return;
    accepting = false;
    Lesson.Task t = lesson.task();
    if (!t.retry && !t.recall) {
      boolean core = Memory.core(m);
      Memory card = b.card(i, m);
      if (m == Scenes.MODE) {
        Scenes.mark(b, i, "try");
        if (correct) Scenes.mark(b, i, "right");
        b.put(Scenes.stat(b, i, "miss"), correct ? 0 : 1);
      } else if (core) {
        int picked = -1;
        if (!correct)
          if (!b.vocab())
            for (int j = 0; j < b.words.size(); j++)
              if (b.word(j)[Memory.COLUMN[m]].equals(chosen)) {
                picked = j;
                break;
              }
        card.review(correct, b.today(), mode == -1, picked);
        if (card.last != 0) b.set("fs" + m + k, card.save());
        if (seen(i) == 0) b.set("first" + k, b.day());
        b.put("seen" + k, seen(i) + 1);
        b.put("score" + k, b.level(i));
        b.put("retry" + k, b.retries(i) > 0 ? 1 : 0);
      } else {
        b.put("extra" + m + k, b.num("extra" + m + k, 0) + 1);
        if (correct) b.put("right" + m + k, b.num("right" + m + k, 0) + 1);
      }
      b.put("attempts" + b.day(), b.num("attempts" + b.day(), 0) + 1);
      if (correct) b.put("hits" + b.day(), b.num("hits" + b.day(), 0) + 1);
    }
    if (!correct) {
      boolean repeated = t.retry || t.recall;
      t.skill = m;
      t.retry = true;
      lesson.errors.add(i);
      checkpoint();
      correction(i, m, chosen, repeated);
      return;
    }
    completeTask(true);
  }

  void contrast(LinearLayout row, int i, String caption) {
    String[] w = b.word(i);
    LinearLayout side = box(false);
    side.setGravity(Gravity.CENTER);
    side.setBackground(paper(0xfff5f5f4, 0xfff5f5f4));
    side.setPadding(dp(4), dp(9), dp(4), dp(9));
    TextView captionLabel = label(caption, 13, MUTE);
    captionLabel.setGravity(Gravity.CENTER);
    side.addView(captionLabel);
    TextView pair = label(w[0] + " " + w[1], 35, INK);
    pair.setTypeface(Typeface.SERIF);
    pair.setGravity(Gravity.CENTER);
    side.addView(pair);
    TextView hear = label(w[2], 16, INK);
    hear.setCompoundDrawables(icon(6, INK, 18), null, null, null);
    hear.setCompoundDrawablePadding(dp(8));
    side.addView(hear, new LinearLayout.LayoutParams(-2, -2));
    side.setOnClickListener(v -> voice.play(i, 0));
    cell(row, side);
  }

  void correction(int i, int m, String chosen, boolean repeated) {
    String[] w = b.word(i);
    reset("再记一次");
    space(18);
    if (b.vocab() || m == 1 || m == 3 || m == Scenes.MODE) {
      heading("正确答案", chosen.isEmpty() ? "" : "刚才选了 " + chosen, null);
      title(w[3] + "   " + w[6]);
      if (!b.reading(i).isEmpty()) hint(b.reading(i));
      if (!w[7].isEmpty()) text(w[7]);
      if (!w[8].isEmpty()) hint(w[8]);
      btn("听单词", () -> voice.play(i, 4));
      if (!lesson.quiet) voice.play(i, 4);
    } else {
      int wrong = -1;
      if (!chosen.isEmpty())
        for (int j = 0; j < b.words.size(); j++)
          if (b.word(j)[Memory.COLUMN[m]].equals(chosen)) {
            wrong = j;
            break;
          }
      LinearLayout row = box(true);
      add(row);
      contrast(row, i, "正确答案");
      if (wrong >= 0 && wrong != i) contrast(row, wrong, "刚才选了");
      else if (!chosen.isEmpty()) hint("刚才输入了 " + chosen);
      gap();
      text(Kana.tip(i));
      if (wrong >= 0 && !Kana.tip(i).equals(Kana.tip(wrong))) hint(Kana.tip(wrong));
      gap();
      heading(w[3].equals(w[6]) ? w[3] : w[3] + "  ·  " + w[6], "听单词", () -> voice.play(i, 4));
      hint(w[4] + "    /    " + w[5]);
      if (!lesson.quiet) voice.play(i, 0);
    }
    space(22);
    if (repeated) {
      button("先记下，继续", true, () -> completeTask(false));
      btn("再试一次", this::question);
    } else button("再试一次", true, this::question);
  }

  void completeTask(boolean success) {
    lesson.advance(success);
    checkpoint();
    if (lesson.ended()) finishRound();
    else if (success) advance(this::question);
    else question();
  }

  int unlock = -1;

  void finishRound() {
    unlock = -1;
    quiz = false;
    FixedAlbum.sync(this, false);
    if (mode < 0) {
      if (!done(mode == -2)) {
        b.put("sessions:" + b.role(), b.sessions(b.role()) + 1);
        for (int n = 0; n < Journal.AT.length; n++)
          if (b.sessions(b.role()) == Journal.AT[n]) unlock = n;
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
    summary();
  }

  void summary() {
    reset("本组完成");
    space(20);
    title(lesson.legacy ? "本组练习完成" : "一次答对 " + lesson.first + " / " + lesson.baseCount() + " 题");
    if (lesson.corrected > 0 || lesson.recalled > 0)
      hint(
          "重答通过 "
              + lesson.corrected
              + " 次"
              + (lesson.recalled > 0 ? "    ·    隔题想起 " + lesson.recalled + " 次" : ""));
    if (lesson.errors.isEmpty() && mode < 0) {
      hint(
          mode == -1
              ? "已认识 " + lesson.questions.size() + (b.vocab() ? " 个词，明天再独立回想。" : " 个假名，明天再独立回想。")
              : "复习了 " + lesson.questions.size() + (b.vocab() ? " 个词。" : " 个假名。"));
    }
    gap();
    if (mode < 0 && b.day().equals(b.get("done", ""))) hint("✓  今日已打卡");
    if (mode < 0) new Journal(this).feedback();
    boolean nextOld = mode == -1;
    boolean more =
        mode < 0
            && (pending(nextOld) != null || (!done(nextOld) && !candidates(nextOld).isEmpty()));
    if (more) button(nextOld ? "开始复习" : "开始新课", true, () -> start(nextOld));
    button(mode < 0 ? "回到今天" : "返回课程", !more, () -> go(mode < 0 ? 0 : 1));
    space(12);
    if (!lesson.errors.isEmpty()) {
      heading("下次再练", "点按预览锁屏", null);
      for (int j : lesson.errors) {
        String[] w = b.word(j);
        entry(
            2,
            b.vocab() ? w[3] : w[0] + "    " + w[1] + "    " + w[2],
            b.vocab() ? w[6] : w[3],
            () -> {
              openWall(j);
              backPage =
                  () -> {
                    tab = 1;
                    summary();
                  };
            });
      }
      hint("重答和隔题回想不增加掌握度。");
    }
    if (!mistakes().isEmpty()) entry(8, "错题本", "查看", this::notebook);
  }

  void blockInput(ViewGroup layer) {
    for (int i = 0; i < layer.getChildCount(); i++) {
      View v = layer.getChildAt(i);
      if (v instanceof ViewGroup) blockInput((ViewGroup) v);
      v.setEnabled(false);
    }
  }

  void advance(Runnable next) {
    int ticket = epoch;
    instruction.setText("✓  正确");
    instruction.setTypeface(Typeface.DEFAULT_BOLD);
    blockInput(page);
    page.postDelayed(
        () -> {
          if (epoch == ticket && quiz && !isDestroyed() && !isFinishing()) next.run();
        },
        300);
  }

  void library() {
    if (b.vocab()) {
      new Courses(this).library();
      return;
    }
    reset("课程    /    词库");
    backPage = () -> go(1);
    int learned = 0;
    for (int i = 0; i < 46; i++) if (b.solid(i) == 6) learned++;
    heading("学习范围", "返回课程", backPage);
    hint("已掌握 " + learned + " / 46");
    meter(learned, 46);
    Runnable viewWalls = () -> openWall(b.range("scope").get(0));
    String scope = b.get("scope", "あいうえお");
    TextView count = heading("已选 " + scope.length() + " 个", "查看壁纸", viewWalls);
    hint("点按选词，长按编辑。下方短线表示掌握度。");
    gap();
    TextView preview = action("查看 " + scope.length() + " 张壁纸", true, viewWalls);
    TextView[] cells = new TextView[b.words.size()];
    View[] editors = new View[cells.length];

    // Keep the ScrollView's children attached even for bulk changes.
    class Selection {
      void toggle(String k) {
        String current = b.get("scope", "あいうえお");
        apply(current.contains(k) ? current.replace(k, "") : current + k);
      }

      void apply(String next) {
        if (next.isEmpty()) {
          toast("至少保留一个假名");
          return;
        }
        b.set("scope", next);
        count.setText("已选 " + next.length() + " 个");
        preview.setText("查看 " + next.length() + " 张壁纸");
        for (int i = 0; i < cells.length; i++) {
          TextView cell = cells[i];
          String id = b.id(i);
          boolean enabled = next.contains(id);
          if (cell.isSelected() == enabled) continue;
          cell.setSelected(enabled);
          cell.setTextColor(enabled ? WHITE : INK);
          cell.setBackground(actionBackground(enabled));
          cell.setContentDescription(id + " 掌握度 " + b.level(i) + "%" + (enabled ? " 已选" : " 未选"));
          editors[i].setVisibility(enabled ? View.VISIBLE : View.GONE);
        }
      }
    }
    Selection selection = new Selection();
    for (int start = 0; start < 46; ) {
      int n = start == 35 || start == 43 ? 3 : 5;
      LinearLayout row = box(true);
      add(row);
      for (int j = 0; j < n; j++) {
        int i = start + j;
        String k = b.id(i);
        boolean selected = scope.contains(k);
        int level = b.level(i);
        TextView v = cells[i] = action(k, selected, () -> selection.toggle(k));
        v.setSelected(selected);
        v.setTextSize(21);
        v.setMinHeight(dp(50));
        v.setPadding(0, dp(4), 0, dp(4));
        v.setContentDescription(k + " 掌握度 " + level + "%" + (selected ? " 已选" : " 未选"));
        android.graphics.drawable.Drawable mark =
            new android.graphics.drawable.Drawable() {
              Paint pen = new Paint(3);

              public void draw(Canvas g) {
                Rect r = getBounds();
                pen.setStrokeCap(Paint.Cap.ROUND);
                pen.setStrokeWidth(dp(2));
                pen.setColor(v.isSelected() ? 0xff555555 : 0xffe2e2e2);
                g.drawLine(0, dp(2), r.width(), dp(2), pen);
                pen.setColor(v.isSelected() ? WHITE : INK);
                if (level > 0) g.drawLine(0, dp(2), r.width() * level / 100f, dp(2), pen);
              }

              public void setAlpha(int alpha) {
                pen.setAlpha(alpha);
              }

              public void setColorFilter(ColorFilter f) {
                pen.setColorFilter(f);
              }

              public int getOpacity() {
                return PixelFormat.TRANSLUCENT;
              }
            };
        mark.setBounds(0, 0, dp(23), dp(4));
        v.setCompoundDrawables(null, null, null, mark);
        v.setCompoundDrawablePadding(dp(4));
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
    pair("全选", () -> selection.apply(Kana.ORDER), "仅あ行", () -> selection.apply("あいうえお"));
    gap();
    add(preview);
    space(9);
    entry(
        2,
        "按进度推荐壁纸",
        "查看推荐",
        () -> {
          tab = 2;
          wallOffset = 0;
          new PickPage(this).open();
        });
    int listStart = page.getChildCount();
    for (int j = 0; j < cells.length; j++) {
      int i = j;
      String[] w = b.word(i);
      TextView link =
          action(
              b.id(i)
                  + "     "
                  + w[3]
                  + "    ·    "
                  + w[6]
                  + "       "
                  + (b.art(i).isEmpty() ? "纸面" : "有图"),
              false,
              () -> {
                current = i;
                edit();
              });
      editors[i] = link;
      link.setVisibility(cells[i].isSelected() ? View.VISIBLE : View.GONE);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.bottomMargin = dp(9);
      page.addView(link, lp);
    }
    fold(listStart, "逐词编辑");
  }

  WallPreview previewView;
  TextView wallTitle, layoutInfo, clockInfo, hintChoice;
  static final String[] HINTS = {"完整提示", "只看日文", "纯插画", "随掌握度变化"};

  String[] hints() {
    return b.vocab() ? new String[] {"完整提示", "只看原文", "纯插画", "随掌握度变化"} : HINTS;
  }

  void chooseHints() {
    new AlertDialog.Builder(this)
        .setTitle("全部壁纸的学习提示")
        .setSingleChoiceItems(
            hints(),
            b.num("studyHints", 0),
            (dialog, which) -> {
              b.put("studyHints", which);
              dialog.dismiss();
              refreshLayout();
              FixedAlbum.sync(this, false);
            })
        .setNegativeButton("取消", null)
        .setNeutralButton(
            "自动规则",
            (d, w) ->
                new AlertDialog.Builder(this)
                    .setMessage(
                        b.vocab()
                            ? "巩固一个方向后隐藏翻译，两个方向都巩固后只留插画。待纠正或没有插画时保留完整提示。"
                            : "选择随掌握度变化后，巩固 3 个方向时隐藏中文和罗马音，全部 6"
                                + " 个方向巩固后只保留插画。有待纠正的方向或没有插画时显示完整提示。不会修改已保存的排版。")
                    .setPositiveButton("返回", (a, z) -> chooseHints())
                    .show())
        .show();
  }

  LinearLayout styles;
  int wallOffset;
  volatile int artTicket;
  TextView modeMarker, activeRange, errorNote, stopButton, cancelBatch;

  void reloadArt() {
    int ticket = ++artTicket, i = current;
    WallPreview view = previewView;
    view.ready = false;
    view.invalidate();
    work(
        io,
        () -> {
          if (ticket != artTicket) return;
          Bitmap pic = null;
          try {
            pic = b.image(i);
          } catch (IOException ignored) {
          }
          Bitmap result = pic;
          ui(
              () -> {
                if (view == previewView && ticket == artTicket) {
                  view.show(i, result);
                  refreshLayout();
                } else if (result != null) result.recycle();
              });
        });
  }

  void refreshLayout() {
    if (previewView != null) previewView.invalidate();
    if (!onWall || styles == null || clockInfo == null) return;
    Placement p = b.placement(current);
    if (hintChoice != null) {
      int setting = b.num("studyHints", 0);
      boolean paper = previewView != null && previewView.ready && previewView.art == null;
      int shown = paper ? Caption.FULL : b.captionMode(current);
      boolean hidden = shown != Caption.FULL;
      wallTitle.setText(hidden ? "看答案" : wordTitle());
      wallTitle.setCompoundDrawables(hidden ? icon(3, INK, 20) : null, null, null, null);
      wallTitle.setCompoundDrawablePadding(dp(9));
      wallTitle.setTextSize(hidden ? 17 : 19);
      hintChoice.setText(
          "学习提示     "
              + (paper ? "纸面 · 完整提示" : (setting == Caption.AUTO ? "自动 · " : "") + hints()[shown]));
    }
    displayStyle(p.style);
    layoutInfo.setText(
        "图片 "
            + Math.round(p.zoom * 100)
            + "%   ·   卡片 "
            + Math.round(p.size * 100)
            + "%   ·   本张自动保存");
    clockInfo.setText(
        "顶部纯色 " + p.top + "%   ·   文字底边 " + Math.round((1762 + p.shift) / 21f) + "%   ·   自动保存");
  }

  void preview() {
    WallPreview img =
        previewView = new WallPreview(this, false, this::refreshLayout, onWall ? this::next : null);
    img.setOnClickListener(
        v -> {
          Dialog dialog =
              new Dialog(this, android.R.style.Theme_Material_Light_NoActionBar_Fullscreen);
          WallPreview full = new WallPreview(this, true, this::refreshLayout, null);
          full.show(img.index, img.art);
          full.setOnClickListener(x -> dialog.dismiss());
          dialog.setContentView(full);
          dialog.show();
          dialog.getWindow().setLayout(-1, -1);
          dialog.getWindow().getDecorView().setSystemUiVisibility(5894);
        });
    int height =
        Math.min(dp(502), Math.round(getResources().getDisplayMetrics().heightPixels * .54f));
    int width =
        Math.max(
            dp(115),
            Math.min(
                getResources().getDisplayMetrics().widthPixels - dp(150),
                Math.round(height / b.aspect())));
    LinearLayout.LayoutParams lp =
        new LinearLayout.LayoutParams(width, Math.round(width * b.aspect()));
    lp.gravity = 17;
    if (onWall) {
      LinearLayout stage = box(true);
      stage.setGravity(Gravity.CENTER);
      add(stage);
      for (int side : new int[] {-1, 1}) {
        if (side == 1) stage.addView(img, lp);
        TextView arrow = label("", 12, INK);
        arrow.setGravity(Gravity.CENTER);
        arrow.setMinHeight(dp(84));
        arrow.setCompoundDrawables(null, icon(side == -1 ? 12 : 5, INK, 24), null, null);
        arrow.setContentDescription(side == -1 ? "上一张" : "下一张");
        arrow.setOnClickListener(v -> next(side));
        cell(stage, arrow);
      }
    } else page.addView(img, lp);
    reloadArt();
  }

  String wordTitle() {
    if (b.vocab()) return b.tag(current);
    return b.id(current) + "   " + b.word(current)[3] + "   /   " + b.word(current)[5];
  }

  void revealWord(int i) {
    String[] w = b.word(i);
    String answer = w[3] + (w[3].equals(w[6]) ? "" : "  ·  " + w[6]);
    AlertDialog dialog =
        new AlertDialog.Builder(this)
            .setTitle(b.vocab() ? b.title() : w[0] + "   " + w[1] + "    " + w[2])
            .setMessage(answer + "\n" + b.reading(i) + "\n\n" + w[7] + "\n" + w[8])
            .setNeutralButton("听单词", null)
            .setNegativeButton("听例句", null)
            .setPositiveButton("收起", null)
            .create();
    dialog.setOnDismissListener(d -> voice.stop());
    dialog.show();
    dialog.getButton(DialogInterface.BUTTON_NEUTRAL).setOnClickListener(v -> voice.play(i, 4));
    if (w[7].isEmpty()) dialog.getButton(DialogInterface.BUTTON_NEGATIVE).setVisibility(View.GONE);
    else
      dialog.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener(v -> voice.play(i, 7));
  }

  void next(int delta) {
    List<Integer> list = b.range("scope");
    int p = list.indexOf(current);
    current = list.get(p < 0 ? 0 : Math.floorMod(p + delta, list.size()));
    reloadArt();
    refreshLayout();
  }

  void selectStyle(int style) {
    Placement p = b.placement(current);
    b.savePlacement(current, p.theme(style, p.dark));
    refreshLayout();
  }

  void displayStyle(int style) {
    for (int j = 0; j < 2; j++) {
      TextView v = (TextView) styles.getChildAt(j);
      v.setTextColor(j == style ? WHITE : INK);
      v.setBackground(paper(j == style ? INK : WHITE, j == style ? INK : 0xffdedede));
      v.setSelected(j == style);
    }
  }

  void resize(int target, float factor) {
    Placement p = b.placement(current);
    if (target == Placement.IMAGE && b.art(current).isEmpty()) {
      toast("当前是黑白纸面，暂无图片");
      return;
    }
    float focusY = target == Placement.IMAGE ? (2100 + p.top * 21) / 2f : 1762 + p.shift;
    Placement result = p.change(target, 0, 0, factor, 500, focusY);
    if (previewView != null && previewView.ready && previewView.art != null) {
      float[] wh = Book.imageSize(previewView.art, result, 1000f * b.aspect());
      result = result.bounded(wh[0], wh[1]);
    }
    b.savePlacement(current, result);
    refreshLayout();
  }

  void movePart(int part, int delta) {
    b.savePlacement(current, b.placement(current).drag(part, delta));
    refreshLayout();
  }

  String modeName() {
    int m = b.num("mode", 0);
    if (m != 0 && !Rotation.running) return restartingRotation ? "正在恢复" : "轮换未运行";
    return m == 0 ? "轮换关闭" : m == 1 ? "熄屏更换" : m == 1440 ? "每天" : m + " 分钟";
  }

  void wall() {
    reset("CANVAS    /    " + modeName());
    primary = true;
    onWall = true;
    wallTitle = heading("", "范围 " + b.range("scope").size() + " 张", () -> go(3));
    wallTitle.setMinHeight(dp(48));
    wallTitle.setGravity(Gravity.CENTER_VERTICAL);
    wallTitle.setOnClickListener(v -> revealWord(current));
    preview();
    space(10);
    LinearLayout apply = box(true);
    add(apply);
    cell(
        apply,
        action(
            "仅设这一张",
            false,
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
                    })));
    cell(apply, action("锁屏轮换", true, this::rotation));
    entry(
        2,
        "按进度推荐",
        !b.pinned() || b.num("smartWalls", 0) == 0 ? "查看推荐" : "使用中",
        () -> new PickPage(this).open());
    hintChoice = label("学习提示", 15, INK);
    hintChoice.setGravity(Gravity.CENTER_VERTICAL);
    hintChoice.setMinHeight(dp(48));
    hintChoice.setCompoundDrawables(null, null, icon(5, MUTE, 16), null);
    hintChoice.setOnClickListener(v -> chooseHints());
    add(hintChoice);
    hairline();
    batteryHelp =
        action(
            "后台受限  ·  查看一瞥的电池设置",
            false,
            () -> {
              try {
                startActivity(
                    new Intent(
                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null)));
              } catch (ActivityNotFoundException e) {
                toast("请打开系统设置 → 应用程序 → 一瞥 → 电池");
              }
            });
    add(batteryHelp);
    activeRange = label(rotationStatus(), 13, MUTE);
    add(activeRange);
    activeRange.setVisibility(b.num("mode", 0) == 0 ? View.GONE : View.VISIBLE);
    if (Build.VERSION.SDK_INT >= 29) {
      entry(
          2,
          "三星相册轮换",
          b.num("fixed", 0) == 1 ? b.pinned() ? "固定 15 张 · 同步中" : "其他课程同步中" : "固定 15 张 / 导出",
          () -> FixedAlbum.menu(this));
      if (!b.get("fixedError", "").isEmpty()) hint(b.get("fixedError", ""));
    }
    space(8);
    int layoutStart = page.getChildCount();
    int style = b.placement(current).style;
    styles = box(true);
    add(styles);
    for (int j = 0; j < 2; j++) {
      int choice = j;
      cell(styles, action(j == 0 ? "A   渐隐页脚" : "B   双栏便签", style == j, () -> selectStyle(choice)));
    }
    layoutInfo = label("", 13, MUTE);
    add(layoutInfo);
    hint("卡片可拖过时钟区或移出画面。拖分界线两端调留白，双指缩放，轻点放大。");
    pair("图片 −", () -> resize(Placement.IMAGE, .9f), "图片 ＋", () -> resize(Placement.IMAGE, 1.1f));
    pair("卡片 −", () -> resize(Placement.TEXT, .9f), "卡片 ＋", () -> resize(Placement.TEXT, 1.1f));
    pair("↑  上移", () -> movePart(Placement.TEXT, -42), "↓  下移", () -> movePart(Placement.TEXT, 42));
    btn(
        "卡片回到原位",
        () -> {
          Placement p = b.placement(current);
          b.savePlacement(
              current,
              new Placement(p.top, 0, p.style, p.dark, p.zoom, p.x, p.y, p.size, p.offset));
          refreshLayout();
        });
    btn(
        "仅重置本张布局",
        () -> {
          b.savePlacement(current, new Placement(28, 0));
          refreshLayout();
        });
    rule();
    heading("时钟留白", "", null);
    clockInfo = label("", 13, MUTE);
    add(clockInfo);
    refreshLayout();
    pair(
        "－  3%",
        () -> movePart(Placement.CLOCK, -63), "＋  3%", () -> movePart(Placement.CLOCK, 63));
    pair(
        "纯白",
        () -> {
          Placement p = b.placement(current);
          b.savePlacement(current, p.theme(p.style, 0));
          refreshLayout();
        },
        "纯黑",
        () -> {
          Placement p = b.placement(current);
          b.savePlacement(current, p.theme(p.style, 1));
          refreshLayout();
        });

    fold(layoutStart, "调整布局与时钟留白");
    entry(4, "学习伙伴", b.role(), this::companions);
    progress = label(b.get("batch", ""), 13, MUTE);
    add(progress);
    cancelBatch = action("停止后续生成", false, () -> stop = true);
    add(cancelBatch);
    cancelBatch.setVisibility(busy ? View.VISIBLE : View.GONE);

    pair("编辑这一张", this::edit, "批量生成", () -> generate(b.range("scope")));

    btn("导出当前成品", () -> export(true));
    stopButton = action("关闭轮换", false, () -> rotate(0));
    add(stopButton);
    stopButton.setVisibility(b.num("mode", 0) == 0 ? View.GONE : View.VISIBLE);
    errorNote = label(b.get("error", ""), 13, MUTE);
    add(errorNote);
    updateRotationStatus();
    int ticket = epoch, offset = wallOffset;
    scroll.post(
        () -> {
          if (ticket == epoch) scroll.scrollTo(0, offset);
        });
  }

  void permission() {
    if (Build.VERSION.SDK_INT >= 33
        && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0)
      requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 2);
  }

  TextView batteryHelp;
  boolean restartingRotation;

  protected void onResume() {
    super.onResume();
    restoreRotation();
    updateRotationStatus();
  }

  // A replacement install or a vendor process stop can leave an enabled rotation without a service.
  // Resume the exact saved range, never silently opt in or adopt an edited course selection.
  void restoreRotation() {
    if (restartingRotation
        || Rotation.running
        || b.num("mode", 0) <= 0
        || b.num("fixed", 0) != 0
        || b.wallBook().get("active", "").isEmpty()
        || b.wallBook().range("active").isEmpty()) return;
    try {
      startForegroundService(new Intent(this, Rotation.class));
      restartingRotation = true;
      page.postDelayed(
          () -> {
            restartingRotation = false;
            if (!isDestroyed() && !isFinishing()) updateRotationStatus();
          },
          800);
    } catch (IllegalStateException | SecurityException e) {
      b.set("error", "系统未允许恢复轮换，请检查后台限制后重新开启。");
    }
  }

  void updateRotationStatus() {
    if (!onWall || activeRange == null || stopButton == null || errorNote == null) return;
    boolean enabled = b.num("mode", 0) != 0;
    batteryHelp.setVisibility(
        enabled && getSystemService(ActivityManager.class).isBackgroundRestricted()
            ? View.VISIBLE
            : View.GONE);
    activeRange.setText(rotationStatus());
    activeRange.setVisibility(enabled ? View.VISIBLE : View.GONE);
    stopButton.setVisibility(enabled ? View.VISIBLE : View.GONE);
    modeMarker.setText("CANVAS    /    " + modeName());
    errorNote.setText(b.get("error", ""));
  }

  String rotationStatus() {
    if (b.num("mode", 0) != 0 && !Rotation.running)
      return restartingRotation ? "正在恢复轮换…" : "轮换未运行，点「锁屏轮换」重新开启。";
    if (b.num("mode", 0) != 0 && !b.pinned())
      return "正在轮换 · " + b.wallBook().title() + "。点锁屏轮换可改用本课。";
    if (b.num("mode", 0) != 0 && b.num("smartWalls", 0) != 0) {
      StringBuilder ids = new StringBuilder();
      for (int i : b.wallpaperRange("active")) ids.append(b.tag(i)).append(b.vocab() ? "  " : "");
      return "推荐轮换    "
          + ids
          + (b.get("rotationResult", "").isEmpty() ? "" : "\n" + b.get("rotationResult", ""));
    }
    return b.num("mode", 0) == 0
        ? "自动轮换已关闭"
        : "正在轮换    "
            + (b.vocab()
                ? b.title() + " · " + b.range("active").size() + " 张"
                : b.get("active", ""))
            + (b.range("active").size() == 1 ? "\n仅选了 1 张，扩大范围后重新开启轮换。" : "")
            + (b.get("rotationResult", "").isEmpty() ? "" : "\n" + b.get("rotationResult", ""))
            + (b.range("active").equals(b.range("scope")) ? "" : "\n范围已更改，请重新开启轮换以应用。");
  }

  void rotation() {
    if (b.num("fixed", 0) == 1) {
      confirm("开启直接换图会暂停固定相册同步，已有照片保留。", this::chooseRotation);
      return;
    }
    chooseRotation();
  }

  void chooseRotation() {

    new AlertDialog.Builder(this)
        .setTitle("自动轮换 · 仅在熄屏后更换")
        .setItems(
            new String[] {"每次熄屏 · 确认后立即提交", "满 15 分钟", "满 1 小时", "满 6 小时", "满 24 小时", "关闭轮换"},
            (d, j) -> {
              if (!b.pinned() && j != 5) b.put("smartWalls", 0);
              rotate(new int[] {1, 15, 60, 360, 1440, 0}[j]);
            })
        .show();
  }

  void rotate(int m) {
    boolean starting = b.num("mode", 0) == 0 || !b.pinned();
    b.put("mode", m);
    Intent intent = new Intent(this, Rotation.class);
    if (m == 0) {
      b.wallBook().put("smartWalls", 0);
      stopService(intent);
    } else {
      permission();
      if (starting
          || b.num("smartWalls", 0) == 0
          || b.get("active", "").isEmpty()
          || b.num("fixed", 0) == 1) b.set("active", b.get("scope", "あいうえお"));
      b.set("wallCourse", b.courseId);
      try {
        b.set("error", "");
        b.set("rotationResult", "");
        startForegroundService(intent);
        if (b.num("fixed", 0) == 1) {
          b.put("fixed", 0);
          if (onWall) wall();
        }
        page.postDelayed(
            () -> {
              if (!isDestroyed()) updateRotationStatus();
            },
            800);
        toast(m == 1 ? "已开启。下次熄屏后更换锁屏" : "已开启。到期后等屏幕熄灭再更换");
      } catch (Exception e) {
        b.put("mode", 0);
        b.put("smartWalls", 0);
        toast("系统未允许启动轮换");
      }
    }
    updateRotationStatus();
  }

  void edit() {
    int i = current;
    String k = b.id(i);
    String[] a = b.word(i);
    reset("EDIT    /    " + b.tag(i));
    title(a[3].equals(a[6]) ? a[3] : a[3] + "   ·   " + a[6]);
    if (!b.reading(i).isEmpty()) hint(b.reading(i));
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
    if (!b.sample(b.role(), i).isEmpty())
      btn(
          "恢复当前角色内置插画",
          () -> {
            b.set(b.artKey(b.role(), i), b.sample(b.role(), i));
            edit();
          });
    EditText jp = input(b.vocab() ? "例句" : "日语例句", a[7]), cn = input("中文翻译", a[8]);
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
          if (!b.vocab() && (val(jp).isEmpty() || val(cn).isEmpty())
              || val(jp).length() > (b.vocab() ? 180 : 30)
              || val(cn).length() > (b.vocab() ? 180 : 30)) {
            toast(b.vocab() ? "例句及翻译各限 180 字" : "例句和翻译需为 1 至 30 字");
            return;
          }
          b.set("jp" + k, val(jp));
          b.set("cn" + k, val(cn));
          b.set("scene" + k, val(scene));
          go(2);
        });
  }

  void gallery() {
    int group = Club.index(b.role());
    gallery(group < 0 ? 3 : group, Math.max(0, current / 9));
  }

  void gallery(int group, int index) {
    reset("COLLECTION");
    heading("插画作品库", "当前词 · " + b.word(current)[3], null);
    hint("选中插画可查看原图、关联单词或分享。");
    LinearLayout tabs = box(true);
    add(tabs);
    for (int r = 0; r < 4; r++) {
      int pick = r;
      String label = r == 3 ? "自选" : Club.NAMES[r].substring(2);
      cell(tabs, action(label, r == group, () -> gallery(pick, 0)));
    }
    ArrayList<String> names = new ArrayList<>();
    if (group < 3) {
      for (int j = 0; j < Club.COUNT; j++) names.add(Club.sample(Club.NAMES[group], j));
    } else {
      names.add("rain");
      for (String f : getFilesDir().list())
        if (f.startsWith("art-")) {
          boolean reference = false;
          for (Map.Entry<String, ?> e : b.p.getAll().entrySet())
            if (e.getKey().startsWith("ref") && f.equals(e.getValue())) reference = true;
          if (!reference) names.add(f);
        }
    }
    int pages = (names.size() + 8) / 9;
    int pageNo = Math.min(index, pages - 1);
    LinearLayout controls = box(true);
    add(controls);
    cell(controls, action("‹", false, () -> gallery(group, Math.floorMod(pageNo - 1, pages))));
    TextView position = label((pageNo + 1) + " / " + pages, 15, INK);
    position.setGravity(17);
    position.setMinHeight(dp(48));
    cell(controls, position);
    cell(controls, action("›", false, () -> gallery(group, (pageNo + 1) % pages)));
    int ticket = epoch;
    for (int row = 0; row < 3; row++) {
      LinearLayout grid = box(true);
      add(grid);
      for (int col = 0; col < 3; col++) {
        int j = pageNo * 9 + row * 3 + col;
        LinearLayout tile = box(false);
        cell(grid, tile);
        if (j >= names.size()) continue;
        String name = names.get(j);
        boolean active = name.equals(b.art(current));
        String desc =
            group == 3
                ? (name.equals("rain") ? "雨衣" : ("自选 " + j))
                : b.vocab() ? "插画 " + (j + 1) : b.id(j) + " · " + b.word(j)[3];
        ImageView img = new ImageView(this);
        img.setContentDescription(desc);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setBackground(paper(0xffeeeeee, active ? INK : WHITE));
        img.setClipToOutline(true);
        tile.addView(img, -1, dp(142));
        TextView tag = label((active ? "✓ " : "") + desc, 13, INK);
        tag.setGravity(17);
        tile.addView(tag);
        tile.setOnClickListener(v -> artDetails(name, desc, group, pageNo));
        work(
            io,
            () -> {
              if (epoch != ticket) return;
              BitmapFactory.Options options = new BitmapFactory.Options();
              options.inSampleSize = 4;
              try (InputStream in = b.openArt(name)) {
                Bitmap pic = BitmapFactory.decodeStream(in, null, options);
                ui(
                    () -> {
                      if (ticket == epoch) img.setImageBitmap(pic);
                      else if (pic != null) pic.recycle();
                    });
              }
            });
      }
    }
  }

  void artDetails(String name, String desc, int group, int pageNo) {
    reset("COLLECTION");
    heading(desc, "返回作品库", () -> gallery(group, pageNo));
    int ticket = epoch;
    ImageView image = new ImageView(this);
    image.setAdjustViewBounds(true);
    image.setMaxHeight(dp(465));
    add(image);
    work(
        io,
        () -> {
          try (InputStream in = b.openArt(name)) {
            Bitmap bmp = BitmapFactory.decodeStream(in);
            ui(
                () -> {
                  if (ticket == epoch) image.setImageBitmap(bmp);
                  else if (bmp != null) bmp.recycle();
                });
          }
        });
    String links = "";
    for (int i = 0; i < b.words.size(); i++) if (name.equals(b.art(i))) links += b.tag(i) + " ";
    hint(links.isEmpty() ? "尚未关联到当前伙伴" : b.role() + " · 已关联 " + links);
    pair(
        "关联到「" + b.word(current)[3] + "」",
        () -> {
          b.set(b.artKey(b.role(), current), name);
          go(2);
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
                    gallery(group, pageNo);
                  }));
  }

  void share(String name) {
    work(
        io,
        () -> {
          ContentValues cv = new ContentValues();
          cv.put("_display_name", "Glance-" + name + (name.equals("rain") ? ".png" : ""));
          cv.put("mime_type", name.endsWith(".jpg") ? "image/jpeg" : "image/png");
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
                    if (onWall) {
                      progress.setText("准备生成…");
                      cancelBatch.setVisibility(View.VISIBLE);
                    } else go(2);
                    network.execute(
                        () -> {
                          int ok = 0, failed = 0;
                          String errors = "";
                          for (int i : list) {
                            if (stop || Thread.currentThread().isInterrupted()) break;
                            String[] a = b.word(i);
                            String scene = b.get("scene" + b.id(i), "");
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
                                if (onWall) {
                                  progress.setText(b.get("batch", ""));
                                  cancelBatch.setVisibility(View.GONE);
                                  reloadArt();
                                }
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
        img.setContentDescription(name + " · 样图 " + (k + 1));
        img.setOnClickListener(
            v -> {
              b.set("role", name);
              current = b.vocab() ? b.range("scope").get(0) : idx;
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
    reset("我的");
    primary = true;
    title("我的手帐");
    companionLink();
    entry(3, "伙伴手帐", new Journal(this).progress(), () -> new Journal(this).show());
    entry(1, "编辑角色与参考图", "", this::roles);
    entry(2, "插画作品库", "", this::gallery);
    space(20);
    int engines = page.getChildCount();
    entry(2, "文生图", b.get("drawmodel", "未设置"), () -> provider("draw"));
    entry(10, "图生图", b.get("editmodel", "未设置"), () -> provider("edit"));
    entry(3, "语言模型", b.get("chatmodel", "未设置"), () -> provider("chat"));
    space(20);
    fold(engines, "模型接口");
    heading("学习与数据", "", null);
    if (b.vocab()) entry(6, "系统发音", b.language(), () -> voice.play(current, 4));
    else
      entry(
          6,
          "日语发音",
          "真人假名 · 试听",
          () -> {
            String[] items = {
              "あ   a", "し   shi", "つ   tsu", "ふ   fu", "り   ri", "ん   n", "录音来源 · Linkup Nippon"
            };
            new AlertDialog.Builder(this)
                .setTitle("五十音录音 · Kaori sensei")
                .setItems(
                    items,
                    (d, j) -> {
                      if (j < 6) voice.play(new int[] {0, 11, 17, 27, 39, 45}[j], 0);
                      else
                        try {
                          startActivity(
                              new Intent(
                                  Intent.ACTION_VIEW,
                                  Uri.parse("https://linkupnippon.com/table-of-hiragana/")));
                        } catch (ActivityNotFoundException ex) {
                          toast("linkupnippon.com/table-of-hiragana/");
                        }
                    })
                .show();
          });
    int min = b.num("alarm", -1);
    entry(
        11,
        "每日提醒",
        (min < 0 ? "关闭" : String.format(Locale.ROOT, "%02d:%02d", min / 60, min % 60)),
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
    entry(7, "近七天记录", "", this::history);
    space(10);
    int dataStart = page.getChildCount();
    hint("此处备份五十音进度、范围、例句、绘画场景和全局打卡。其他课程请在「切换课程」中导出教材，暂不包含其学习进度。");
    pair("导出备份", () -> export(false), "合并导入", () -> confirm("同名记录将被导入内容覆盖。", () -> pick(12)));
    fold(dataStart, "备份与导入");
  }

  void pick(int code) {
    startActivityForResult(
        new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(code == 30 ? "*/*" : code == 12 ? "application/json" : "image/*"),
        code);
  }

  void export(boolean pic) {
    startActivityForResult(
        new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .setType(pic ? "image/jpeg" : "application/json")
            .putExtra(
                Intent.EXTRA_TITLE,
                pic
                    ? "Glance-" + (b.vocab() ? String.valueOf(current + 1) : b.id(current)) + ".jpg"
                    : "Glance-" + b.day() + ".json"),
        pic ? 13 : 14);
  }

  boolean number(String k) {
    return k.matches("(hits|attempts|stamp)\\d{4}-\\d{2}-\\d{2}|retry[ぁ-ん]")
        || k.matches("sessions:.{1,64}")
        || k.equals("days")
        || k.matches("(seen|score|due|extra[136]|right[136])[ぁ-ん]");
  }

  boolean field(String k) {
    return number(k) || k.matches("scope|review|new|done|(first|jp|cn|scene|fs[025789])[ぁ-ん]");
  }

  protected void onActivityResult(int code, int status, Intent data) {
    super.onActivityResult(code, status, data);
    if (status != RESULT_OK || data == null) return;
    Uri uri = data.getData();
    if (code == 30 || code == 31) {
      new Courses(this).document(code, uri);
      return;
    }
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
                  if (k.startsWith("fs")) Memory.read(v);
                  if (v.length() > 2000) throw new IOException();
                  if (k.equals("scope")) {
                    String clean = "";
                    for (int j = 0; j < 46; j++)
                      if (v.indexOf(Kana.ORDER.charAt(j)) >= 0) clean += Kana.ORDER.charAt(j);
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
