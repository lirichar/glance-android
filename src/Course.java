package ink.glance.study;

import android.content.*;
import java.io.*;
import java.util.*;
import org.json.*;

// External course packs are data only. No local paths, remote assets or code are accepted.
final class Course {
  static final String KANA = "kana", ENGLISH = "travel-en", FORMAT = "glance.course.v1";
  static final int MAX = 1000;
  final String id, title, language;
  final int version;
  final List<String> ids = new ArrayList<>();
  final List<String[]> words = new ArrayList<>();
  final List<Integer> pictures = new ArrayList<>();
  final JSONObject data;
  String clearExample;

  Course(JSONObject o) throws JSONException {
    if (!FORMAT.equals(o.optString("format"))) throw new JSONException("课程包格式不对");
    data = o;
    id = slug(o, "id");
    if (KANA.equals(id)) throw new JSONException("保留的课程编号");
    title = text(o, "title", 36, true);
    language = text(o, "language", 35, true);
    if (!language.matches("[a-zA-Z]{2,3}(-[a-zA-Z0-9]{2,8})*")) throw new JSONException("语言代码无效");
    if (!(o.opt("version") instanceof Integer)) throw new JSONException("版本号应为整数");
    version = o.getInt("version");
    if (version < 1 || version > 100000000) throw new JSONException("版本号无效");
    JSONArray list = o.getJSONArray("items");
    if (list.length() < 1 || list.length() > MAX)
      throw new JSONException("每门课需要 1 至 " + MAX + " 个词");
    Set<String> labels = new HashSet<>(), identifiers = new HashSet<>();
    for (int i = 0; i < list.length(); i++) {
      JSONObject row = list.getJSONObject(i);
      String key = slug(row, "id"),
          term = text(row, "term", 60, true),
          meaning = text(row, "meaning", 80, true);
      if (!identifiers.add(key)) throw new JSONException("词条 ID 重复");
      if (!labels.add(term.toLowerCase(Locale.ROOT))) throw new JSONException("词条重复，请合并词义");
      String reading = text(row, "reading", 60, false);
      String example = text(row, "example", 180, false),
          translation = text(row, "translation", 180, false);
      if (row.has("art") && !(row.opt("art") instanceof Integer))
        throw new JSONException("插画编号应为整数");
      int art = row.optInt("art", -1);
      if (art < -1 || art >= Club.COUNT) throw new JSONException("插画编号超出范围");
      ids.add("@" + id + "/" + key);
      words.add(
          new String[] {
            term, meaning, reading, term, reading, reading, meaning, example, translation
          });
      pictures.add(art);
    }
  }

  static String text(JSONObject obj, String field, int size, boolean required)
      throws JSONException {
    Object raw = obj.opt(field);
    if (raw != null && !(raw instanceof String)) throw new JSONException(field + " 需要文本");
    String s = obj.optString(field, "").trim();
    if ((required && s.isEmpty()) || s.length() > size || s.matches("(?s).*\\p{Cntrl}.*"))
      throw new JSONException(field + " 为空、过长或含换行");
    return s;
  }

  static String slug(JSONObject obj, String field) throws JSONException {
    String s = text(obj, field, 64, true);
    if (!s.matches("[A-Za-z0-9][A-Za-z0-9._-]*")) throw new JSONException("ID 仅支持英文、数字、点、短横线和下划线");
    return s;
  }

  static Course parse(InputStream in) throws Exception {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    Provider.copy(in, out, 2000000);
    return new Course(new JSONObject(out.toString("UTF-8").replaceFirst("^\\uFEFF", "")));
  }

  static Course load(Context c, String id) {
    if (KANA.equals(id)) return null;
    String raw = c.getSharedPreferences("book", 0).getString("pack:" + id, "");
    try {
      if (!raw.isEmpty()) return new Course(new JSONObject(raw));
      if (ENGLISH.equals(id))
        try (InputStream in = c.getAssets().open("travel-en.json")) {
          return parse(in);
        }
    } catch (Exception bad) {
      throw new IllegalStateException("课程无法读取", bad);
    }
    return null;
  }

  static String field(String id, String key) {
    return KANA.equals(id) ? key : "course:" + id + ":" + key;
  }

  // Joining by stable term ID also preserves a user's subset when a publisher changes order.
  String retained(String old, String fallback) {
    List<String> keys = new ArrayList<>(ids);
    keys.retainAll(Arrays.asList(old.split(",")));
    return keys.isEmpty() ? fallback : String.join(",", keys);
  }

  void install(Context c, Course prior, boolean personal) throws Exception {
    synchronized (Course.class) {
      save(c, prior, personal);
    }
  }

  private void save(Context c, Course prior, boolean personal) throws Exception {
    SharedPreferences p = c.getSharedPreferences("book", 0);
    Course now = load(c, id);
    if ((now == null) != (prior == null)
        || now != null
            && (now.version != prior.version
                || version <= now.version
                || !language.equals(now.language))) throw new IOException("版本冲突，请重新导入");
    String raw = data.toString();
    if (raw.getBytes("UTF-8").length > 2000000) throw new IOException("课程包超过 2 MB");
    SharedPreferences.Editor edit = p.edit().putString("pack:" + id, raw);
    String all = String.join(",", ids);
    String oldAll = prior == null ? "" : String.join(",", prior.ids);
    String scope = p.getString(field(id, "scope"), oldAll);
    String selected = scope.equals(oldAll) ? all : retained(scope, all);
    if (personal && prior != null) {
      List<String> included = new ArrayList<>(Arrays.asList(selected.split(",")));
      for (String key : ids)
        if (!prior.ids.contains(key) && !included.contains(key)) included.add(key);
      selected = String.join(",", included);
    }
    edit.putString(field(id, "scope"), selected);
    String active = p.getString(field(id, "active"), "");
    if (!active.isEmpty())
      edit.putString(field(id, "active"), active.equals(oldAll) ? all : retained(active, selected));
    if (prior != null) {
      int last = p.getInt(field(id, "last"), -1);
      edit.putInt(
          field(id, "last"),
          last < 0 || last >= prior.ids.size() ? -1 : ids.indexOf(prior.ids.get(last)));
      if (!selected.equals(scope))
        for (String k : new String[] {"pendingNew", "pendingReview"}) edit.remove(field(id, k));
    }
    if (clearExample != null) edit.remove("jp" + clearExample).remove("cn" + clearExample);
    if (!edit.commit()) throw new IOException("课程保存失败");
  }
}
