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
    return click(v, label, false);
  }

  boolean click(View v, String label, boolean exact) {
    if (v instanceof TextView
        && (exact
            ? ((TextView) v).getText().toString().equals(label)
            : ((TextView) v).getText().toString().startsWith(label))) {
      if (v.isClickable()) return v.performClick();
      if (v.getParent() instanceof View && ((View) v.getParent()).isClickable())
        return ((View) v.getParent()).performClick();
    }
    if (v instanceof ViewGroup) {
      ViewGroup g = (ViewGroup) v;
      for (int j = 0; j < g.getChildCount(); j++)
        if (click(g.getChildAt(j), label, exact)) return true;
    }
    return false;
  }

  void tap(String s) {
    assertTrue(s, click(a.page, s));
  }

  void listenAndChoose(int target) {
    TextView listen = a.page.findViewWithTag(Integer.valueOf(target));
    listen.performClick();
    tap("确认选择");
  }

  void advance() {
    Shadows.shadowOf(android.os.Looper.getMainLooper())
        .idleFor(360, java.util.concurrent.TimeUnit.MILLISECONDS);
  }

  @Test
  public void retryAndResume() {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      a.b.set("scope", "あ");
      a.start(false);
      tap("开始答题");
      a.answer(0, false, 5, "い");
      show("retry");
      assertFalse(a.done(false));
      String before = a.b.card(0, 5).save();
      tap("再试一次");
      a.answer(0, false, 5, "い");
      assertEquals(before, a.b.card(0, 5).save());
      a.go(0);
      a.start(false);
      assertTrue(a.lesson.task().retry);
      assertEquals(5, a.activeMode);
      tap("あ");
      advance();
      assertEquals(before, a.b.card(0, 5).save());
      a.go(0);
      a.start(false);
      assertEquals(2, a.activeMode);
      tap("ア");
      assertEquals(1, a.lesson.first);
      assertEquals(1, a.lesson.errors.size());
      assertTrue(a.done(false));
      assertEquals(0, a.b.level(0));
      a.b.set("firstあ", "2020-01-01");
      a.start(true);
      a.answer(0, true, a.activeMode, "");
      advance();
      assertEquals(6, a.activeMode);
      a.answer(0, false, 6, "i");
      tap("再试一次");
      assertEquals(6, a.activeMode);
      assertFalse(a.done(true));
      ((EditText) a.page.findViewWithTag("romaji")).setText("A");
      tap("确认");
      assertTrue(a.done(true));
      assertEquals(1, a.lesson.first);
      assertEquals(1, a.lesson.errors.size());
    }
  }

  @Test
  public void mixedRoundPersistsAndDefersErrors() throws Exception {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      a.b.set("scope", Kana.ORDER);
      int today = a.b.today();
      for (int n = 0; n < 46; n++) {
        a.b.put("seen" + a.b.id(n), 2);
        a.b.set(
            "first" + a.b.id(n), java.time.LocalDate.now().minusDays(n == 45 ? 15 : 1).toString());
      }
      Memory weak = new Memory();
      weak.review(false, today - 1, false, 17);
      a.b.set("fs2し", weak.save());
      a.b.put("retryし", 1);
      a.current = 11;
      a.go(0);
      flush();
      show("mixedHome");
      assertEquals(4, a.nav.getChildCount());
      a.start(true);
      assertEquals(8, a.lesson.questions.size());
      assertEquals(45, (int) a.lesson.questions.get(0));
      assertTrue(a.lesson.questions.contains(11));
      assertEquals(10, a.lesson.baseCount());
      assertEquals(6, a.lesson.tasks.get(8).skill);
      assertEquals(6, a.lesson.tasks.get(9).skill);
      while (a.lesson.task().i != 11) {
        a.answer(a.lesson.task().i, true, a.activeMode, "");
        advance();
      }
      assertEquals(2, a.activeMode);
      a.answer(11, false, 2, "ツ");
      show("compare");
      int slot = a.lesson.task().slot;
      String record = a.b.card(11, 2).save();
      tap("再试一次");
      assertNotEquals(slot, a.lesson.task().slot);
      tap("シ");
      advance();
      assertEquals(11, a.lesson.tasks.size());
      for (int j = 0; j < 2; j++) {
        a.answer(a.lesson.task().i, true, a.activeMode, "");
        advance();
      }
      assertTrue(a.lesson.task().recall);
      a.go(0);
      a.start(true);
      assertTrue(a.lesson.task().recall);
      assertEquals(11, a.lesson.task().i);
      show("recall");
      tap("シ");
      advance();
      assertEquals(record, a.b.card(11, 2).save());
      while (a.quiz) {
        a.answer(a.lesson.task().i, true, a.activeMode, "");
        advance();
      }
      assertEquals(10, a.b.num("attempts" + a.b.day(), 0));
      assertEquals(9, a.lesson.first);
      assertEquals(1, a.lesson.recalled);
      assertTrue(a.done(true));
      assertNull(a.pending(true));
      show("mixedSummary");
      tap("し    シ");
      flush();
      assertEquals(11, a.previewView.index);
      a.onBackPressed();
      assertEquals(1, a.tab);
      assertEquals(1, a.b.num("days", 0));
      tap("回到今天");
    }
  }

  @Test
  public void smallGroupAndUpgrade() {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      Book b = a.b;
      String scope = "あいうえお";
      b.set("scope", scope);
      for (int i = 0; i < 5; i++) {
        b.put("seen" + b.id(i), 2);
        b.set("first" + b.id(i), java.time.LocalDate.now().minusDays(1).toString());
      }
      a.start(true);
      for (int n = 0; n < 10; n += 2) {
        Lesson.Task one = a.lesson.tasks.get(n), two = a.lesson.tasks.get(n + 1);
        assertEquals(one.i, two.i);
        assertTrue(Memory.core(one.skill) && Memory.core(two.skill));
        assertNotEquals(one.skill, two.skill);
      }
      a.go(0);
      String prior = Round.save(b.day(), scope, scope, 2, 1);
      b.set("pendingReview", prior);
      b.set("pendingReviewStep", prior + "|1|6|true");
      a.start(true);
      assertEquals(2, a.lesson.task().i);
      assertTrue(a.lesson.task().retry);
      assertEquals(6, a.activeMode);
      a.answer(2, true, 6, "u");
      advance();
      assertTrue(a.pending(true).legacy);
      assertEquals(3, a.lesson.task().i);
      b.set("scope", "あいうえ");
      assertNull(a.pending(true));
    }
  }

  TextView findText(View v, String title) {
    if (v instanceof TextView && ((TextView) v).getText().toString().equals(title))
      return (TextView) v;
    if (v instanceof ViewGroup) {
      ViewGroup g = (ViewGroup) v;
      for (int j = 0; j < g.getChildCount(); j++) {
        TextView result = findText(g.getChildAt(j), title);
        if (result != null) return result;
      }
    }
    return null;
  }

  @Test
  public void libraryKeepsPositionEvenBeforeNextFrame() {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      a.go(3);
      show("scopeTop");
      a.scroll.scrollTo(0, 152);
      int y = a.scroll.getScrollY();
      assertTrue(y > 0);
      int ticket = a.epoch;
      TextView item = findText(a.page, "か");
      assertFalse(item.isSelected());
      for (int j = 0; j < 9; j++) {
        item.performClick();
        assertSame(item, findText(a.page, "か"));
        assertEquals(j % 2 == 0, item.isSelected());
        assertEquals(y, a.scroll.getScrollY());
        assertEquals(ticket, a.epoch);
      }
      assertNotNull(findText(a.page, "已选 6 个"));
      assertNotNull(findText(a.page, "查看 6 张壁纸"));
      assertTrue(a.scopeKey().contains("か"));
      tap("全选");
      assertEquals(46, a.scopeKey().length());
      assertTrue(findText(a.page, "ん").isSelected());
      assertEquals(y, a.scroll.getScrollY());
      tap("仅あ行");
      assertEquals("あいうえお", a.scopeKey());
      assertFalse(item.isSelected());
      assertEquals(y, a.scroll.getScrollY());
      tap("逐词编辑");
      LinearLayout links = (LinearLayout) a.page.getChildAt(a.page.getChildCount() - 2);
      assertTrue(links.isShown());
      assertFalse(links.getChildAt(5).isShown());
      item.performClick();
      assertTrue(links.getChildAt(5).isShown());
      assertEquals(ticket, a.epoch);
      for (String id : new String[] {"い", "う", "え", "お", "か", "あ"})
        findText(a.page, id).performClick();
      assertEquals("あ", a.scopeKey());
      assertEquals(y, a.scroll.getScrollY());
      assertTrue(findText(a.page, "あ").isSelected());
    }
  }

  @Test
  public void recommendationsUseRealEvidenceWithoutChangingCourse() throws Exception {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      Book b = a.b;
      String scope = "あいうえおむ";
      b.set("scope", scope);
      b.set("active", "かきく");
      assertEquals(5, new WallPicks(b, WallPicks.SCOPE).ids.size());
      for (int i : new int[] {0, 1, 2, 3, 4, 11, 14}) b.put("seen" + b.id(i), 2);
      b.set("firstい", b.day());
      Memory error = new Memory();
      error.review(false, b.today(), false, 17);
      b.set("fs2し", error.save());
      b.set("fs9お", error.save());
      Memory due = new Memory();
      due.review(true, b.today() - 10, false, -1);
      b.set("fs5う", due.save());
      WallPicks picks = new WallPicks(b, WallPicks.SCOPE);
      assertTrue(picks.hasHistory);
      assertEquals(java.util.Arrays.asList(4, 1, 2), picks.ids.subList(0, 3));
      assertTrue(picks.reasons.get(4).contains("片 → 平"));
      assertTrue(picks.reasons.get(2).contains("到期"));
      assertFalse(picks.ids.contains(11));
      a.go(2);
      tap("按进度推荐");
      flush();
      show("recommend");
      tap("含全部已学");
      flush();
      show("recommendMore");
      tap("用推荐轮换");
      var alert = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
      assertEquals(0, b.num("smartWalls", 0));
      alert.getButton(-2).performClick();
      assertEquals(0, b.num("smartWalls", 0));
      assertEquals(scope, a.scopeKey());
      b.put("mode", 15);
      new PickPage(a).apply(WallPicks.HISTORY);
      assertEquals(15, b.num("mode", 0));
      assertEquals("かきく", b.get("active", ""));
      assertTrue(b.wallpaperRange("active").contains(11));
      assertEquals(b.wallpaperRange("scope"), b.wallpaperRange("active"));
      assertEquals(0, b.num("attempts" + b.day(), 0));
      tap("按进度推荐");
      tap("停止推荐");
      assertEquals(java.util.Arrays.asList(5, 6, 7), b.wallpaperRange("active"));
      assertEquals(scope, a.scopeKey());
    }
  }

  @Test
  public void recommendationsFollowProgressAndAvoidEmptyRotation() {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      Book b = a.b;
      b.set("scope", Kana.ORDER);
      b.put("smartWalls", WallPicks.SCOPE);
      for (int j = 0; j < 46; j++) b.put("seen" + b.id(j), 2);
      assertEquals(8, b.wallpaperRange("active").size());
      assertFalse(b.wallpaperRange("active").contains(45));
      Memory error = new Memory();
      error.review(false, b.today(), false, 2);
      b.set("fs5ん", error.save());
      assertEquals(Integer.valueOf(45), b.wallpaperRange("active").get(0));
      Memory solid = new Memory();
      solid.review(true, b.today() - 5, false, -1);
      solid.review(true, b.today(), false, -1);
      for (int j = 0; j < 46; j++)
        for (int m : Memory.MODES) b.set("fs" + m + b.id(j), solid.save());
      assertEquals(2, b.wallpaperRange("active").size());
      b.set("scope", "ん");
      assertEquals(45, b.choose(b.wallpaperRange("active")));
      b.set("scope", "あいうえおかきく");
      int[] weights = new int[46];
      java.util.Arrays.fill(weights, 1);
      weights[3] = 15;
      int[] slots = Slots.plan(b.range("scope"), weights, new int[15], 5, true);
      assertEquals(8, java.util.Arrays.stream(slots).distinct().count());
    }
  }

  @Test
  public void sceneRecallIsIndependent() throws Exception {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      a.b.set("scope", "あいうえお");
      Scenes.mark(a.b, 1, "lock");
      a.go(1);
      tap("场景回忆");
      tap("开始回忆");
      assertEquals(1, a.lesson.task().i);
      flush();
      show("scene");
      tap("想不起来");
      tap("再试一次");
      flush();
      tap("犬");
      advance();
      assertEquals(0, a.seen(1));
      assertEquals(1, a.b.num(Scenes.stat(a.b, 1, "try"), 0));
      assertEquals(1, a.b.num(Scenes.stat(a.b, 1, "miss"), 0));
      assertEquals(0, a.b.level(1));
      assertTrue(a.lesson.tasks.get(3).recall);
    }
  }

  @Test
  public void partnerMilestones() throws Exception {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      a.b.set("scope", "あ");
      a.start(false);
      tap("开始答题");
      tap("あ");
      advance();
      tap("ア");
      assertEquals(0, a.unlock);
      tap("解锁了新场景");
      flush();
      show("note");
      tap("回到手帐");
      flush();
      show("journal");
      assertEquals(1, new Journal(a).count());
      a.b.set("role", Club.NAMES[1]);
      assertEquals(0, new Journal(a).count());
      a.b.put("sessions:" + a.b.role(), 10);
      assertEquals(3, new Journal(a).count());
    }
  }

  @Test
  public void travelCourseAndResume() throws Exception {
    Book original = new Book(RuntimeEnvironment.getApplication());
    original.set("scope", "あいう");
    original.set("active", "しす");
    original.set("studying", Course.ENGLISH);
    original.put("seenあ", 4);
    original.set("pendingNew", "preserve");
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      Book b = a.b;
      assertTrue(b.vocab());
      assertEquals(12, b.range("scope").size());
      assertEquals("station", b.tag(0));
      assertEquals("しす", b.wallBook().get("active", ""));
      flush();
      show("englishHome");
      a.go(1);
      show("englishStudy");
      tap("切换课程");
      show("packs");
      a.onBackPressed();
      tap("词库与学习范围");
      show("englishLibrary");
      tap("station");
      flush();
      show("englishDetail");
      tap("预览锁屏");
      flush();
      show("englishWall");
      a.go(0);
      a.start(false);
      flush();
      show("wordTeach");
      tap("开始答题");
      show("wordQuiz");
      tap("车站");
      advance();
      assertEquals(9, a.activeMode);
      a.answer(0, false, 9, "park");
      assertEquals(1, b.retries(0) > 0 ? 1 : 0);
      assertEquals(0, b.level(0));
      a.go(0);
      tap("继续");
      assertTrue(a.lesson.task().retry);
      tap("station");
      advance();
      assertEquals(1, a.lesson.task().i);
      assertEquals(1, a.lesson.errors.size());
      assertEquals(4, original.num("seenあ", 0));
      assertEquals("preserve", original.get("pendingNew", ""));
      assertEquals("あいう", original.get("scope", ""));
      while (a.quiz) {
        if (a.lesson.task().introduce) tap("开始答题");
        int i = a.lesson.task().i;
        String option = b.word(i)[a.activeMode == 2 ? 6 : 3];
        assertTrue(option + " " + i + " " + a.activeMode, click(a.page, option, true));
        advance();
      }
      assertTrue(a.done(false));
      assertEquals("", original.get("new", ""));
      assertEquals(1, b.num("days", 0));
      assertEquals(0, b.level(0));
      b.set("first" + b.id(0), "2020-01-01");
      b.set("scope", b.id(0));
      a.start(true);
      assertEquals(2, a.activeMode);
      a.answer(0, true, 2, "车站");
      advance();
      assertEquals(25, b.level(0));
      assertEquals(0, original.level(0));
      assertFalse(b.get("active", "").equals("しす"));
      a.go(2);
      flush();
      tap("按进度推荐");
      flush();
      show("englishPicks");
    }
  }

  Course example(int version, String... ids) throws Exception {
    org.json.JSONArray items = new org.json.JSONArray();
    for (String s : ids)
      items.put(
          new org.json.JSONObject()
              .put("id", s)
              .put("term", "word " + s)
              .put("meaning", "释义 " + s)
              .put("example", "Example " + version));
    return new Course(
        new org.json.JSONObject()
            .put("format", Course.FORMAT)
            .put("id", "demo")
            .put("version", version)
            .put("language", "en")
            .put("title", "个人词库")
            .put("items", items));
  }

  @Test
  public void courseUpgradePreservesWordIdentity() throws Exception {
    var ctx = RuntimeEnvironment.getApplication();
    Course first = example(1, "a", "ab", "c");
    first.install(ctx, null, false);
    Book old = new Book(ctx, "demo");
    old.set("scope", old.id(1));
    old.set("active", old.id(1));
    old.put("last", 1);
    old.put("seen" + old.id(1), 9);
    old.set(old.artKey(old.role(), 1), "rain");
    old.savePlacement(1, new Placement(37, 10));
    Memory m = new Memory();
    m.review(true, old.today() - 4, false, -1);
    m.review(true, old.today(), false, -1);
    old.set("fs2" + old.id(1), m.save());
    old.put("studyHints", Caption.AUTO);
    assertEquals(Caption.JAPANESE, old.captionMode(1));
    old.set("fs9" + old.id(1), m.save());
    assertEquals(Caption.SCENE, old.captionMode(1));
    Course second = example(2, "ab", "z", "a");
    second.install(ctx, first, false);
    Book now = new Book(ctx, "demo");
    assertEquals("Example 2", now.word(0)[7]);
    assertEquals(9, now.num("seen" + now.id(0), 0));
    assertEquals(100, now.level(0));
    assertEquals(0, now.level(2));
    assertEquals("rain", now.art(0));
    assertEquals(37, now.placement(0).top);
    assertEquals(0, now.num("last", -1));
    assertEquals(java.util.Arrays.asList(0), now.range("scope"));
    assertEquals(java.util.Arrays.asList(0), now.range("active"));
    assertThrows(Exception.class, () -> first.install(ctx, second, false));
    assertThrows(Exception.class, () -> example(3, "dup", "dup"));
    assertThrows(Exception.class, () -> example(3, "../escape"));
    assertThrows(Exception.class, () -> example(3));
    assertEquals(2, Course.load(ctx, "demo").version);
    Course third = example(3, "z");
    third.install(ctx, second, false);
    assertEquals(1, new Book(ctx, "demo").range("active").size());
  }

  @Test
  public void personalOneWord() throws Exception {
    var ctx = RuntimeEnvironment.getApplication();
    Course c = example(1, "one");
    c.install(ctx, null, true);
    new Book(ctx).set("studying", "demo");
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      a.start(false);
      tap("开始答题");
      tap("揭晓答案");
      tap("想起来了");
      advance();
      tap("揭晓答案");
      tap("想起来了");
      advance();
      assertTrue(a.done(false));
      assertEquals(0, a.b.level(0));
      a.openWall(0);
      flush();
      show("personalWall");
      a.gallery();
      a.go(3);
      tap("添加单词");
      show("personalAdd");
      a.go(1);
      tap("场景回忆");
      tap("去配图");
      flush();
      assertEquals(0, a.previewView.index);
    }
  }

  @Test
  public void systemKeyboardAndSubmit() {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      a.begin(java.util.Arrays.asList(11, 44), 6);
      EditText field = a.page.findViewWithTag("romaji");
      assertEquals(java.util.Locale.US, field.getImeHintLocales().get(0));
      assertTrue(
          (field.getImeOptions() & android.view.inputmethod.EditorInfo.IME_FLAG_FORCE_ASCII) != 0);
      assertEquals(
          android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
          field.getInputType() & android.text.InputType.TYPE_MASK_VARIATION);
      tap("确认");
      field.setText("是");
      field.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
      assertEquals(0, a.b.num("attempts" + a.b.day(), 0));
      field.setText(" ＳＨＩ ");
      field.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
      field.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
      advance();
      assertEquals(1, a.lesson.first);
      assertEquals(44, a.lesson.task().i);
      EditText second = a.page.findViewWithTag("romaji");
      assertEquals("", second.getText().toString());
      second.setText("Wo");
      tap("确认");
      assertFalse(a.quiz);
      assertEquals(2, a.lesson.first);
      assertEquals(2, a.b.num("attempts" + a.b.day(), 0));
      assertEquals(0, a.b.level(11));
    }
  }

  @Test
  public void resumeOnlyEnabledRotation() {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      var shadow = Shadows.shadowOf(a.getApplication());
      assertNull(shadow.getNextStartedService());
      a.b.put("mode", 1);
      a.restoreRotation();
      assertNull(shadow.getNextStartedService());
      a.b.set("active", "しすせ");
      a.b.set("scope", "いうえ");
      a.b.put("fixed", 1);
      a.restoreRotation();
      assertNull(shadow.getNextStartedService());
      a.b.put("fixed", 0);
      ctrl.pause().resume();
      assertEquals(
          Rotation.class.getName(), shadow.getNextStartedService().getComponent().getClassName());
      assertEquals("しすせ", a.b.get("active", ""));
      a.restoreRotation();
      assertNull(shadow.getNextStartedService());
      a.b.put("mode", 0);
      a.restartingRotation = false;
      a.restoreRotation();
      assertNull(shadow.getNextStartedService());
    }
  }

  @Test
  public void varietyWithoutOverridingDueSkill() {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      Book book = a.b;
      String scope = Kana.ORDER;
      book.set("scope", scope);
      for (int i = 0; i < 8; i++) {
        book.put("seen" + book.id(i), 2);
        book.set("first" + book.id(i), java.time.LocalDate.now().minusDays(1).toString());
      }
      a.start(true);
      java.util.Set<Integer> skills = new java.util.HashSet<>();
      for (int j = 0; j < 8; j++) skills.add(a.lesson.tasks.get(j).skill);
      assertEquals(6, skills.size());
      Memory[] cards = book.skills(0);
      cards[8].review(false, book.today() - 1, false, 2);
      for (int j = 0; j < 8; j++)
        assertEquals(8, ReviewPlan.reviewSkill(cards, 2, book.today(), j, true, -1));
    }
  }

  @Test
  public void quietPairsAndRecallSpacing() {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      a.b.set("scope", "あいうえお");
      a.start(false);
      tap("下一个假名");
      tap("开始答题");
      tap("不方便听音");
      assertEquals(9, a.activeMode);
      assertEquals(2, a.lesson.tasks.get(1).skill);
      a.answer(0, false, 9, "い");
      tap("再试一次");
      tap("あ");
      advance();
      assertEquals(2, a.activeMode);
      assertEquals(1, a.lesson.tasks.get(2).i);
      assertEquals(1, a.lesson.tasks.get(3).i);
      Lesson saved = a.pending(false);
      assertTrue(saved.quiet);
      assertTrue(saved.tasks.get(4).recall);
      assertEquals(9, saved.tasks.get(4).skill);
      assertEquals(0, saved.tasks.get(4).i);
      assertEquals(0, a.b.card(0, 5).last);
      assertTrue(saved.tasks.get(5).introduce);
      a.go(0);
      a.start(false);
      tap("ア");
      advance();
      assertEquals(9, a.activeMode);
    }
  }

  @Test
  public void wallpaperHints() throws Exception {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      Book b = a.b;
      a.openWall(11);
      flush();
      String layout = b.placement(11).encode();
      String full = b.signature(11);
      assertEquals(Caption.FULL, b.captionMode(11));
      tap("学习提示");
      var dialog = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
      assertTrue(dialog.isShowing());
      dialog.getListView().performItemClick(null, Caption.AUTO, Caption.AUTO);
      assertEquals(Caption.AUTO, b.num("studyHints", 0));
      assertEquals(full, b.signature(11));
      int count = 0;
      for (int m : Memory.MODES) {
        Memory c = new Memory();
        c.review(true, b.today() - 4, false, -1);
        c.review(true, b.today(), false, -1);
        b.set("fs" + m + "し", c.save());
        if (++count == 3) {
          assertEquals(Caption.JAPANESE, b.captionMode(11));
          assertNotEquals(full, b.signature(11));
          a.refreshLayout();
          show("wallJapanese");
          tap("看答案");
          var answer = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
          assertTrue(answer.isShowing());
          TextView message = answer.findViewById(android.R.id.message);
          assertTrue(message.getText().toString().contains(b.word(11)[8]));
          answer.dismiss();
          assertEquals(Caption.AUTO, b.num("studyHints", 0));
        }
      }
      assertEquals(Caption.SCENE, b.captionMode(11));
      assertEquals(0, b.captionHeight(11, true));
      assertTrue(b.captionHeight(11, false) > 0);
      a.refreshLayout();
      show("wallScene");
      assertEquals("看答案", a.wallTitle.getText().toString());
      Memory miss = b.card(11, 2);
      miss.review(false, b.today(), false, 17);
      b.set("fs2し", miss.save());
      assertEquals(Caption.FULL, b.captionMode(11));
      assertEquals(layout, b.placement(11).encode());
      assertEquals(full, b.signature(11));
      assertEquals(Placement.NONE, b.placement(11).hit(500, Placement.BASE, 0, 30));
    }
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
      for (int n = 0; n < 5; n++) {
        if (n % 2 == 0) {
          if (n < 4) tap("下一个假名");
          tap("开始答题");
        }
        if (n == 0) show("quiz");
        tap(a.b.word(n)[0]);
        advance();
        if (n == 0) show("pairing");
        tap(a.b.word(n)[1]);
        advance();
        assertEquals(2 * (n + 1), a.lesson.first);
      }
      show("answer");
      assertEquals(a.b.day(), a.b.get("done", ""));
      assertEquals(0, a.b.level(0));
      tap("回到今天");
      a.begin(java.util.Collections.singletonList(0), 0);
      show("sounds");
      listenAndChoose(0);
      assertEquals(1, a.lesson.first);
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
      tap("调整布局与时钟留白");
      assertTrue(a.clockInfo.isShown());
      tap("调整布局与时钟留白");
      assertFalse(a.clockInfo.isShown());
      a.go(1);
      tap("词库与学习范围");
      tap("逐词编辑");
      a.onBackPressed();
      assertEquals(1, a.tab);
      a.go(4);
      show("settings");
      tap("模型接口");
      tap("备份与导入");
    }
  }

  android.app.AlertDialog importWalk(int version) throws Exception {
    java.io.File f =
        new java.io.File("../../docs/courses/walk-ja-v" + version + ".json").getCanonicalFile();
    assertTrue(f.getPath(), f.isFile());
    a.onActivityResult(
        30, Main.RESULT_OK, new android.content.Intent().setData(android.net.Uri.fromFile(f)));
    flush();
    var d = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
    assertNotNull(d);
    assertTrue(d.isShowing());
    return d;
  }

  @Test
  public void documentImportUpdateAndExport() throws Exception {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      a.b.set("scope", "あい");
      a.go(1);
      tap("切换课程");
      importWalk(1).getButton(-1).performClick();
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
      a = ctrl.get();
      flush();
      a = ctrl.get();
      assertEquals("walk-ja", a.b.courseId);
      assertEquals(8, a.b.range("scope").size());
      a.b.put("seen" + a.b.id(0), 5);
      a.b.set("scope", a.b.id(0));
      a.b.set("jp" + a.b.id(0), "駅に行きます。");
      importWalk(2).getButton(-2).performClick();
      flush();
      assertEquals(1, Course.load(a, "walk-ja").version);
      importWalk(2).getButton(-1).performClick();
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
      a = ctrl.get();
      flush();
      a = ctrl.get();
      assertEquals(2, Course.load(a, "walk-ja").version);
      assertEquals(10, a.b.words.size());
      assertEquals(5, a.seen(2));
      assertEquals(java.util.List.of(2), a.b.range("scope"));
      java.io.File copy = new java.io.File(a.getCacheDir(), "exported.json");
      a.onActivityResult(
          31, Main.RESULT_OK, new android.content.Intent().setData(android.net.Uri.fromFile(copy)));
      flush();
      try (var stream = new java.io.FileInputStream(copy)) {
        Course c = Course.parse(stream);
        assertEquals(2, c.version);
        assertEquals("駅に行きます。", c.words.get(2)[7]);
        assertFalse(c.data.toString().contains("seen@"));
      }
      a.go(1);
      tap("切换课程");
      tap("五十音");
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
      a = ctrl.get();
      assertFalse(a.b.vocab());
      assertEquals("あい", a.b.get("scope", ""));
    }
  }

  @Test
  public void personalLibraryEditor() throws Exception {
    try (var ctrl = Robolectric.buildActivity(Main.class).setup()) {
      a = ctrl.get();
      a.go(1);
      tap("切换课程");
      tap("新建个人词库");
      show("createWords");
      enter("第一个词", "朝");
      enter("中文词义", "早晨");
      tap("创建词库");
      flush();
      a = ctrl.get();
      assertTrue(a.b.courseId.startsWith("mine-"));
      assertEquals("朝", a.b.tag(0));
      assertEquals(3, a.tab);
      tap("添加单词");
      enter("单词", "昨日");
      enter("中文词义", "昨天");
      tap("保存词条");
      flush();
      a = ctrl.get();
      assertEquals(2, a.b.range("scope").size());
      assertEquals(3, a.tab);
      tap("昨日");
      tap("编辑词条");
      enter("中文词义", "昨日，昨天");
      tap("保存词条");
      flush();
      a = ctrl.get();
      assertEquals("昨日，昨天", a.b.word(1)[6]);
      a.go(3);
      tap("昨日");
      tap("从词库移除");
      org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().getButton(-1).performClick();
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
      a = ctrl.get();
      flush();
      a = ctrl.get();
      assertEquals(1, a.b.words.size());
      assertEquals("朝", a.b.tag(0));
    }
  }

  void enter(String name, String value) {
    for (int j = 0; j < a.page.getChildCount(); j++) {
      View v = a.page.getChildAt(j);
      if (v instanceof EditText && name.equals(String.valueOf(v.getContentDescription()))) {
        ((EditText) v).setText(value);
        return;
      }
    }
    fail(name);
  }
}
