package ink.glance.study;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

final class Courses {
  final Main a;
  final Book b;

  Courses(Main host) {
    a = host;
    b = a.b;
  }

  void open() {
    a.reset("课程    /    管理");
    a.backPage = () -> a.go(1);
    a.heading("我的课程", "返回课程", a.backPage).setTextSize(26);
    a.hint("分开保存进度和学习范围。切换课程不会更换锁屏。");
    a.space(12);
    LinkedHashSet<String> names = new LinkedHashSet<>();
    names.add(Course.KANA);
    names.add(Course.ENGLISH);
    for (String key : new TreeSet<>(b.p.getAll().keySet()))
      if (key.startsWith("pack:")) names.add(key.substring(5));
    for (String id : names) {
      Course c = Course.load(a, id);
      String title = c == null ? "五十音" : c.title;
      String note = c == null ? "46 音" : c.words.size() + " 词 · v" + c.version;
      a.entry(3, title, (b.courseId.equals(id) ? "当前 · " : "") + note, () -> switchTo(id));
    }
    a.space(18);
    a.button("新建个人词库", true, this::create);
    a.entry(3, "导入或更新课程包", "JSON 文件", () -> a.pick(30));
    a.entry(2, "从链接获取课程包", "HTTPS", () -> link(""));
    a.hint("同一课程 ID 只接受更高版本。安装前可核对改动。");
    if (!b.vocab()) a.hint("五十音内置专用题型。切到词汇课后可导出教材。");
    if (b.vocab()) {
      a.gap();
      a.entry(1, "导出当前课程包", "教材内容", this::export);
      String url = b.get("source:" + b.courseId, "");
      if (!url.isEmpty()) a.entry(1, "检查教材更新", "核对地址", () -> link(url));
    }
  }

  void switchTo(String id) {
    switchTo(id, -1);
  }

  void switchTo(String id, int libraryPage) {
    if (a.busy) {
      a.toast("请等生成结束再切换课程");
      return;
    }
    b.p
        .edit()
        .putString("studying", id)
        .putBoolean("openCourse", true)
        .putInt("openLibraryPage", libraryPage)
        .apply();
    a.recreate();
  }

  void study() {
    a.reset("课程    /    " + b.language());
    a.primary = true;
    int started = 0, known = 0;
    for (int i = 0; i < b.words.size(); i++) {
      if (a.seen(i) > 0) started++;
      if (b.solid(i) == 2) known++;
    }
    a.heading(b.title(), "学习记录", a::history).setTextSize(24);
    a.heading("已学 " + started + " / " + b.words.size(), "双向掌握 " + known + " 个", null);
    a.meter(started, b.words.size());
    a.space(10);
    a.entry(3, "切换课程", "课程包与个人词库", this::open);
    a.entry(3, "词库与学习范围", b.range("scope").size() + " 个词", () -> a.go(3));
    a.entry(8, "错题本", a.mistakes().size() + " 个", a::notebook);
    a.space(16);
    a.heading("自由练习", "", null);
    if (a.pending(false) != null || !a.candidates(false).isEmpty())
      a.entry(1, a.pending(false) == null ? "学习新词" : "继续新课", "每组最多 5 个", () -> a.start(false));
    if (a.pending(true) != null
        || !a.candidates(true).isEmpty()
        || (!a.done(true) && !a.candidates(true, true).isEmpty()))
      a.entry(
          1,
          a.pending(true) != null ? "继续复习" : a.candidates(true).isEmpty() ? "提前复习" : "到期复习",
          "",
          () -> a.start(true));
    a.entry(2, "场景回忆", "看图想词", () -> new Scenes(a).open());
    a.entry(
        6,
        "专项练习",
        "看词选义 · 看义选词",
        () ->
            new AlertDialog.Builder(a)
                .setTitle("选择方向")
                .setItems(
                    new String[] {"看词选义", "看义选词"},
                    (d, j) -> {
                      List<Integer> list = b.range("scope");
                      Collections.shuffle(list);
                      a.begin(list, j == 0 ? 2 : 9);
                    })
                .show());
    a.hint("两个方向分别跨天通过到期复习才算掌握。发音使用手机上的 " + b.language() + " 语音。");
  }

  void mistakes() {
    a.reset("课程    /    错题");
    a.backPage = () -> a.go(1);
    List<Integer> ids = a.mistakes();
    a.heading("错题本", "返回课程", a.backPage);
    if (ids.isEmpty()) {
      a.hint("当前范围没有待纠正的词。");
      return;
    }
    a.button("再练一次", true, () -> a.begin(ids, 4));
    for (int i : ids) a.entry(3, b.tag(i), b.direction(b.nextSkill(i, true)), () -> detail(i));
  }

  int page;

  void library() {
    a.reset("课程    /    词库");
    a.backPage = () -> a.go(1);
    a.heading(b.title(), "返回课程", a.backPage).setTextSize(23);
    Set<Integer> selected = new TreeSet<>(b.range("scope"));
    TextView count = a.heading("已选 " + selected.size() + " 个", "添加单词", () -> edit(-1));
    if (b.words.size() <= 30 && selected.size() < b.words.size())
      a.btn(
          "全选本课",
          () -> {
            b.set("scope", b.all());
            library();
          });
    a.hint("勾选学习范围。点单词看详情、改例句或配图。");
    page = Math.max(0, Math.min(page, (b.words.size() - 1) / 30));
    if (b.words.size() > 30)
      a.hint("第 " + (page + 1) + " / " + ((b.words.size() + 29) / 30) + " 页");
    List<CheckBox> boxes = new ArrayList<>();
    int from = page * 30, to = Math.min(b.words.size(), from + 30);
    Runnable save =
        () -> {
          ArrayList<String> keys = new ArrayList<>();
          for (int i : selected) keys.add(b.id(i));
          b.set("scope", String.join(",", keys));
          count.setText("已选 " + keys.size() + " 个");
          for (int j = 0; j < boxes.size(); j++)
            boxes.get(j).setChecked(selected.contains(from + j));
        };
    if (b.words.size() > 30)
      a.pair(
          "全选",
          () -> {
            for (int i = 0; i < b.words.size(); i++) selected.add(i);
            save.run();
          },
          "仅本页",
          () -> {
            selected.clear();
            for (int i = from; i < to; i++) selected.add(i);
            save.run();
          });
    a.entry(
        2,
        "按进度推荐壁纸",
        "查看推荐",
        () -> {
          a.tab = 2;
          a.wallOffset = 0;
          new PickPage(a).open();
        });
    if (b.words.size() > 30)
      a.pair(
          "上页",
          () -> {
            if (page > 0) {
              page--;
              library();
            }
          },
          "下页",
          () -> {
            if (to < b.words.size()) {
              page++;
              library();
            }
          });
    for (int j = from; j < to; j++) {
      int i = j;
      LinearLayout row = a.box(true);
      row.setGravity(Gravity.CENTER_VERTICAL);
      a.add(row);
      CheckBox check = new CheckBox(a);
      check.setButtonTintList(android.content.res.ColorStateList.valueOf(Main.INK));
      check.setContentDescription("选择 " + b.tag(i));
      check.setChecked(selected.contains(i));
      boxes.add(check);
      check.setOnClickListener(
          v -> {
            if (check.isChecked()) selected.add(i);
            else if (selected.size() == 1) {
              a.toast("至少保留一个词");
              check.setChecked(true);
              return;
            } else selected.remove(i);
            save.run();
          });
      row.addView(check, a.dp(46), a.dp(56));
      TextView name = a.label(b.tag(i) + "   ·   " + b.word(i)[6], 16, Main.INK);
      row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
      row.addView(a.label("  " + b.solid(i) + "/2", 13, Main.MUTE));
      row.setOnClickListener(v -> detail(i));
      a.hairline();
    }
  }

  void detail(int i) {
    a.reset("词库    /    " + (i + 1));
    a.backPage = this::library;
    a.heading("单词详情", "返回词库", a.backPage);
    new WordQuiz(a).card(i);
    for (int m : b.directions)
      a.entry(
          3,
          b.direction(m),
          b.card(i, m).status(b.today()),
          () -> {
            a.tab = 1;
            a.begin(Collections.singletonList(i), m);
          });
    a.gap();
    a.pair(
        "编辑壁纸",
        () -> {
          a.current = i;
          a.edit();
        },
        "预览锁屏",
        () -> a.openWall(i));
    a.btn("编辑词条", () -> edit(i));
    if (b.words.size() > 1)
      a.btn(
          "从词库移除",
          () -> a.confirm("从课程移除「" + b.tag(i) + "」？原有进度会按词条 ID 保留。", () -> saveItem(i, null)));
  }

  void create() {
    a.reset("课程    /    新建");
    a.backPage = this::open;
    a.heading("新建个人词库", "返回", a.backPage);
    EditText name = a.input("词库名称", "我的词库");
    String[] codes = {"ja-JP", "en-US", "ko-KR", "fr-FR", "de-DE", "es-ES", ""};
    String[] labels = {"日语", "英语", "韩语", "法语", "德语", "西班牙语", "其他语言"};
    int[] language = {0};
    TextView pick = a.action("朗读语言    ·    日语     ﹀", false, () -> {});
    a.add(pick);
    EditText custom = a.input("其他语言代码", "");
    View caption = a.page.getChildAt(a.page.indexOfChild(custom) - 1);
    custom.setSingleLine();
    custom.setHint("如 it-IT");
    custom.setVisibility(View.GONE);
    caption.setVisibility(View.GONE);
    pick.setOnClickListener(
        v ->
            new AlertDialog.Builder(a)
                .setTitle("朗读语言")
                .setSingleChoiceItems(
                    labels,
                    language[0],
                    (dialog, index) -> {
                      language[0] = index;
                      pick.setText("朗读语言    ·    " + labels[index] + "     ﹀");
                      int visible = codes[index].isEmpty() ? View.VISIBLE : View.GONE;
                      custom.setVisibility(visible);
                      caption.setVisibility(visible);
                      dialog.dismiss();
                    })
                .show());
    EditText term = a.input("第一个词", ""), meaning = a.input("中文词义", "");
    a.gap();
    a.button(
        "创建词库",
        true,
        () -> {
          try {
            JSONObject data =
                new JSONObject()
                    .put("format", Course.FORMAT)
                    .put("id", "mine-" + UUID.randomUUID())
                    .put("title", a.val(name))
                    .put(
                        "language",
                        codes[language[0]].isEmpty() ? a.val(custom) : codes[language[0]])
                    .put("version", 1);
            JSONObject first =
                new JSONObject()
                    .put("id", "w1")
                    .put("term", a.val(term))
                    .put("meaning", a.val(meaning));
            install(new Course(data.put("items", new JSONArray().put(first))), null, true, "");
          } catch (JSONException e) {
            a.toast(e.getMessage());
          }
        });
  }

  void edit(int i) {
    a.reset("词库    /    编辑");
    a.backPage =
        () -> {
          if (i < 0) library();
          else detail(i);
        };
    a.heading(i < 0 ? "添加单词" : "编辑词条", "返回", a.backPage);
    if (i >= 0) a.hint("修改会保留原词的学习进度。要学习不同的词，请单独添加。");
    String[] w = i < 0 ? new String[9] : b.word(i);
    EditText term = a.input("单词", w[3]),
        meaning = a.input("中文词义", w[6]),
        reading = a.input("读音或音标（可选）", w[4]),
        example = a.input("例句（可选）", w[7]),
        translation = a.input("译文（可选）", w[8]);
    a.gap();
    a.button(
        "保存词条",
        true,
        () -> {
          try {
            JSONObject row =
                i < 0
                    ? new JSONObject().put("id", UUID.randomUUID().toString())
                    : new JSONObject(
                        b.course.data.getJSONArray("items").getJSONObject(i).toString());
            row.put("term", a.val(term))
                .put("meaning", a.val(meaning))
                .put("reading", a.val(reading))
                .put("example", a.val(example))
                .put("translation", a.val(translation));
            saveItem(i, row);
          } catch (Exception e) {
            a.toast("请检查词条内容");
          }
        });
  }

  void saveItem(int i, JSONObject item) {
    try {
      JSONObject data = new JSONObject(b.course.data.toString());
      JSONArray list = data.getJSONArray("items");
      if (i < 0) list.put(item);
      else if (item == null) list.remove(i);
      else list.put(i, item);
      data.put("version", b.course.version + 1);
      Course next = new Course(data);
      if (i >= 0 && item != null) next.clearExample = b.id(i);
      install(next, b.course, true, "");
    } catch (JSONException e) {
      a.toast(e.getMessage());
    }
  }

  void install(Course next, Course prior, boolean personal, String source) {
    if (a.busy) {
      a.toast("请等生成结束再更新课程");
      return;
    }
    a.work(
        a.io,
        () -> {
          next.install(a, prior, personal);
          if (!source.isEmpty()) b.set("source:" + next.id, source);
          a.ui(
              () -> {
                a.toast("已保存 · " + next.title);
                switchTo(
                    next.id,
                    personal
                        ? (prior == null || next.words.size() > prior.words.size()
                            ? (next.words.size() - 1) / 30
                            : Math.min(page, (next.words.size() - 1) / 30))
                        : -1);
              });
        });
  }

  void review(Course next, String source) {
    Course old = Course.load(a, next.id);
    if (old != null && (old.version >= next.version || !old.language.equals(next.language))) {
      a.toast(
          old.language.equals(next.language)
              ? "当前版本已是 v" + old.version + "，请使用更高版本"
              : "同一课程不能替换语言");
      return;
    }
    int added = 0, changed = 0;
    if (old != null)
      for (int j = 0; j < next.ids.size(); j++) {
        int prev = old.ids.indexOf(next.ids.get(j));
        if (prev < 0) added++;
        else if (!Arrays.equals(next.words.get(j), old.words.get(prev))
            || !next.pictures.get(j).equals(old.pictures.get(prev))) changed++;
      }
    String summary =
        old == null
            ? "安装后可切换学习，已有课程保留。"
            : "新增 "
                + added
                + " · 修改 "
                + changed
                + " · 移除 "
                + (old.ids.size() - next.ids.size() + added)
                + "\n同 ID 词条保留进度。课程包会覆盖本地教材编辑，请先导出需要保留的内容。";
    new AlertDialog.Builder(a)
        .setTitle((old == null ? "导入 · " : "更新 · ") + next.title)
        .setMessage(
            next.language
                + "    "
                + next.words.size()
                + " 词    v"
                + next.version
                + "\n"
                + next.id
                + "\n\n"
                + summary)
        .setNegativeButton("取消", null)
        .setPositiveButton("确认并切换", (d, w) -> install(next, old, false, source))
        .show();
  }

  void link(String source) {
    EditText field = new EditText(a);
    field.setSingleLine();
    field.setHint("https://…/course.json");
    field.setText(source);
    new AlertDialog.Builder(a)
        .setTitle("从 HTTPS 地址读取课程")
        .setView(field)
        .setMessage("请使用可信的公开直链，不要输入密钥。地址会保存在本机供以后检查更新。")
        .setNegativeButton("取消", null)
        .setPositiveButton(
            "检查",
            (d, w) -> {
              String url = a.val(field);
              int ticket = a.epoch;
              a.work(
                  a.network,
                  () -> {
                    java.net.URL parsed = new java.net.URL(url);
                    if (!"https".equals(parsed.getProtocol())
                        || parsed.getUserInfo() != null
                        || parsed.getRef() != null
                        || parsed.getQuery() != null) throw new IOException();
                    HttpsURLConnection conn = (HttpsURLConnection) parsed.openConnection();
                    conn.setConnectTimeout(10000);
                    conn.setReadTimeout(15000);
                    conn.setInstanceFollowRedirects(false);
                    try {
                      if (conn.getResponseCode() != 200) throw new IOException();
                      try (InputStream in = conn.getInputStream()) {
                        Course course = Course.parse(in);
                        a.ui(
                            () -> {
                              if (ticket == a.epoch) review(course, url);
                            });
                      }
                    } finally {
                      conn.disconnect();
                    }
                  });
            })
        .show();
  }

  void export() {
    a.startActivityForResult(
        new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .setType("application/json")
            .putExtra(Intent.EXTRA_TITLE, b.course.id + "-v" + b.course.version + ".json"),
        31);
  }

  void document(int code, Uri uri) {
    if (uri == null) return;
    a.work(
        a.io,
        () -> {
          try {
            if (code == 30) {
              try (InputStream in = a.getContentResolver().openInputStream(uri)) {
                Course next = Course.parse(in);
                a.ui(() -> review(next, ""));
              }
            } else {
              JSONObject copy = new JSONObject(b.course.data.toString());
              for (int i = 0; i < b.words.size(); i++)
                copy.getJSONArray("items")
                    .getJSONObject(i)
                    .put("example", b.word(i)[7])
                    .put("translation", b.word(i)[8]);
              try (OutputStream out = a.getContentResolver().openOutputStream(uri, "wt")) {
                new Course(copy);
                out.write(copy.toString().getBytes("UTF-8"));
              }
              a.ui(() -> a.toast("已导出课程包"));
            }
          } catch (Exception e) {
            a.ui(() -> a.toast("无法读写课程包，请检查 JSON 格式、文件权限和大小"));
          }
        });
  }
}
