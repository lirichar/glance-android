package ink.glance.study;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.json.*;

// One day's task list, including the exact directions to restore after an interruption.
final class Lesson {
  static final class Task {
    final int i;
    int skill, slot = -1;
    boolean introduce, retry, recall;

    Task(int id, int m) {
      i = id;
      skill = m;
    }
  }

  final List<Integer> questions = new ArrayList<>();
  final List<Task> tasks = new ArrayList<>();
  final Set<Integer> errors = new LinkedHashSet<>();
  int position, corrected, recalled, first;
  boolean quiet;
  final String date, scope;

  Lesson(String date, String scope) {
    this.date = date;
    this.scope = scope;
  }

  Task task() {
    return tasks.get(position);
  }

  boolean ended() {
    return position >= tasks.size();
  }

  int baseCount() {
    int n = 0;
    for (Task t : tasks) if (!t.recall) n++;
    return n;
  }

  int basePosition() {
    int n = 0;
    for (int j = 0; j < position; j++) if (!tasks.get(j).recall) n++;
    return n;
  }

  static int firstDay(Book b, int i) {
    try {
      return (int) LocalDate.parse(b.get("first" + b.id(i), "")).toEpochDay();
    } catch (DateTimeParseException e) {
      return 0;
    }
  }

  static Lesson create(Book b, String scope, List<Integer> available, int mode) {
    Lesson l = new Lesson(b.day(), scope);
    if (b.vocab() && mode != Scenes.MODE) {
      l.questions.addAll(available.subList(0, Math.min(5, available.size())));
      for (int i : l.questions) {
        int first = mode == -1 ? 2 : mode == 2 || mode == 9 ? mode : b.nextSkill(i, mode == 4);
        Task t = new Task(i, first);
        t.introduce = mode == -1;
        l.tasks.add(t);
        if (mode < 0) {
          int second = first == 2 ? 9 : 2;
          if (mode == -1 || b.card(i, second).due <= b.today()) l.tasks.add(new Task(i, second));
        }
      }
      return l;
    }
    int day = b.today();
    boolean mixed = mode == -2 && scope.length() > 5;
    if (mixed) {
      List<ReviewPlan.Candidate> options = new ArrayList<>();
      for (int i : available) {
        Memory[] cards = b.skills(i);
        int last = firstDay(b, i);
        for (int m : Memory.MODES) last = Math.max(last, cards[m].last);
        options.add(new ReviewPlan.Candidate(i, scope.indexOf(b.id(i)), last, cards, day));
      }
      l.questions.addAll(ReviewPlan.mixed(options, day));
    } else l.questions.addAll(available.subList(0, Math.min(5, available.size())));
    int start = day;
    if (mode == -2 && !mixed)
      for (int i : l.questions) {
        int since = firstDay(b, i);
        if (since > 0) start = Math.min(start, since);
      }
    for (int j = 0; j < l.questions.size(); j++) {
      int i = l.questions.get(j);
      if (mode == -1) {
        Task t = new Task(i, 5);
        t.introduce = j % 2 == 0;
        l.tasks.add(t);
        l.tasks.add(new Task(i, 2));
      } else if (mode == -2) {
        Memory[] cards = b.skills(i);
        int seen = b.num("seen" + b.id(i), 0);
        int m = ReviewPlan.reviewSkill(cards, seen, day, j, mixed, -1);
        l.tasks.add(new Task(i, m));
        if (!mixed) {
          int other = ReviewPlan.reviewSkill(cards, seen + 1, day, j, false, m);
          boolean spell =
              scope.length() == 1 || (day - start + 1) % 3 == 0 || cards[other].due > day;
          l.tasks.add(new Task(i, spell ? 6 : other));
        }
      } else l.tasks.add(new Task(i, mode == 4 || mode == 10 ? b.nextSkill(i, mode == 4) : mode));
    }
    if (mixed) {
      List<Integer> spell = new ArrayList<>(l.questions);
      spell.sort(Comparator.comparingInt(i -> b.num("extra6" + b.id(i), 0)));
      for (int j = 0; j < Math.min(2, spell.size()); j++) l.tasks.add(new Task(spell.get(j), 6));
    }
    return l;
  }

  // Convert only the remaining audio prompts. Keep two different directions for a paired kana.
  void mute() {
    quiet = true;
    for (int j = position; j < tasks.size(); j++) {
      Task t = tasks.get(j);
      if (!Memory.sameSound(t.skill) && t.skill != 1) continue;
      int pair = (t.skill == 7 || t.skill == 8) ? 9 : 2;
      for (Task other : tasks) {
        if (other == t || other.i != t.i || other.recall) continue;
        if (other.skill == pair) pair = pair == 9 ? 2 : 9;
      }
      t.skill = pair;
      t.slot = -1;
    }
  }

  // The original attempts alone affect FSRS. Check again after two other questions, at most twice
  // per set.
  void advance(boolean success) {
    Task t = task();
    if (success) {
      if (t.recall) {
        if (!t.retry) recalled++;
      } else if (t.retry) {
        corrected++;
        // A second direction for this kana can reveal the answer. Start the gap after it.
        int at = position + 3;
        while (at <= tasks.size()
            && (tasks.get(at - 2).i == t.i
                || tasks.get(at - 1).i == t.i
                || (at < tasks.size() && tasks.get(at).i == t.i))) at++;
        if (at <= tasks.size() && tasks.size() - baseCount() < 2) {
          Task check = new Task(t.i, t.skill);
          check.slot = t.slot;
          check.recall = true;
          tasks.add(at, check);
        }
      } else first++;
    }
    position++;
  }

  String save(Book b) {
    if (ended()) return "";
    try {
      JSONObject json =
          new JSONObject()
              .put("day", date)
              .put("scope", scope)
              .put("pos", position)
              .put("corrected", corrected)
              .put("recalled", recalled)
              .put("first", first)
              .put("quiet", quiet)
              .put("legacy", legacy);
      JSONArray list = new JSONArray();
      for (Task t : tasks)
        list.put(
            new JSONArray()
                .put(b.id(t.i))
                .put(t.skill)
                .put(t.slot)
                .put(t.introduce)
                .put(t.retry)
                .put(t.recall));
      StringBuilder wrong = new StringBuilder();
      for (int i : errors) {
        if (b.vocab() && wrong.length() > 0) wrong.append(",");
        wrong.append(b.id(i));
      }
      return json.put("items", list).put("errors", wrong.toString()).toString();
    } catch (JSONException e) {
      throw new IllegalStateException(e);
    }
  }

  static Lesson read(Book b, String scope, boolean old) {
    String key = old ? "pendingReview" : "pendingNew", raw = b.get(key, "");
    if (raw.isEmpty()) return null;
    StringBuilder alphabet = new StringBuilder();
    for (int j = 0; j < b.words.size(); j++) alphabet.append(b.id(j));
    Lesson l = new Lesson(b.day(), scope);
    if (!raw.startsWith("{")) {
      if (b.vocab()) return null;
      // A 0.11 checkpoint used a pair of questions per kana. Keep that order until this set ends.
      Round r = Round.read(raw, l.date, scope, alphabet.toString());
      if (r == null) return null;
      l.questions.addAll(r.questions);
      for (int i : l.questions) {
        Task t = new Task(i, old ? b.nextSkill(i, false) : 5);
        t.introduce = !old && l.tasks.size() % 4 == 0;
        l.tasks.add(t);
        l.tasks.add(new Task(i, old ? 6 : 2));
      }
      l.position = 2 * r.position;
      l.first = 2 * r.correct;
      String step = b.get(key + "Step", "");
      if (step.startsWith(raw + "|")) {
        String[] fields = step.substring(raw.length() + 1).split("[|]");
        if (fields.length == 3) {
          if ("1".equals(fields[0])) {
            l.position++;
            if (!"true".equals(fields[2])) l.first++;
          }
          Task t = l.task();
          if ("true".equals(fields[2])) l.errors.add(t.i);
          for (int m = 0; m < Memory.LABEL.length; m++)
            if ((m == 6 || Memory.core(m)) && fields[1].equals("" + m)) {
              t.retry = true;
              t.skill = m;
              t.introduce = false;
            }
        }
      }
      // 0.11 kept only a count of fully correct kana. Avoid fabricating per-question scores.
      l.legacy = true;
      return l;
    }
    try {
      JSONObject json = new JSONObject(raw);
      if (!l.date.equals(json.getString("day")) || !scope.equals(json.getString("scope")))
        return null;
      l.position = json.getInt("pos");
      l.corrected = json.getInt("corrected");
      l.recalled = json.getInt("recalled");
      l.first = json.getInt("first");
      l.quiet = json.getBoolean("quiet");
      l.legacy = json.optBoolean("legacy", false);
      JSONArray items = json.getJSONArray("items");
      if (items.length() > 12 || l.position < 0 || l.position >= items.length()) return null;
      for (int j = 0; j < items.length(); j++) {
        JSONArray row = items.getJSONArray(j);
        String k = row.getString(0);
        int m = row.getInt(1);
        if (b.vocab()) {
          if (!(m == 2 || m == 9) || !("," + scope + ",").contains("," + k + ",")) return null;
        } else if (k.length() != 1 || !scope.contains(k) || (!Memory.core(m) && m != 6))
          return null;
        int i = b.vocab() ? b.course.ids.indexOf(k) : alphabet.indexOf(k);
        if (i < 0) return null;
        Task t = new Task(i, m);
        t.slot = row.getInt(2);
        t.introduce = row.getBoolean(3);
        t.retry = row.getBoolean(4);
        t.recall = row.getBoolean(5);
        l.tasks.add(t);
        if (!t.recall && !l.questions.contains(i)) l.questions.add(i);
      }
      if (b.vocab()) {
        for (String k : json.getString("errors").split(",")) {
          int i = b.course.ids.indexOf(k);
          if (l.questions.contains(i)) l.errors.add(i);
        }
      } else
        for (char c : json.getString("errors").toCharArray()) {
          int i = alphabet.indexOf("" + c);
          if (l.questions.contains(i)) l.errors.add(i);
        }
      if (l.questions.isEmpty() || !l.questions.contains(l.task().i)) return null;
      return l;
    } catch (JSONException e) {
      return null;
    }
  }

  boolean legacy;
}
