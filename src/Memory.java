package ink.glance.study;

import static java.lang.Math.*;

// FSRS-6 memory equations, default parameters and Again / Good ratings.
// Reference: open-spaced-repetition/py-fsrs (MIT, assets/FSRS-LICENSE.txt).
// Day steps, independent evidence and the promotion gate are local policy.
final class Memory {
  static final int[] MODES = {0, 5, 2, 7, 8, 9};
  static final String[] LABEL = {
    "平假名 → 音", "听单词选词", "平 → 片", "看词选义", "", "音 → 平假名", "拼罗马音", "片假名 → 音", "音 → 片假名", "片 → 平"
  };
  static final int[] COLUMN = {2, 3, 1, 6, -1, 0, 2, 2, 1, 0};

  static boolean core(int m) {
    for (int v : MODES) if (v == m) return true;
    return false;
  }

  static boolean audioChoice(int m) {
    return m == 0 || m == 7;
  }

  static boolean sameSound(int m) {
    return audioChoice(m) || m == 5 || m == 8;
  }

  double stability, difficulty;
  int last, due, passed, wrong = -1, retry;
  static final double DECAY = -.1542, FACTOR = pow(.9, 1 / DECAY) - 1;

  static double initial(int rating) {
    return 6.4133 - exp(.8334 * (rating - 1)) + 1;
  }

  double recall(int today) {
    return stability == 0 ? 0 : pow(1 + FACTOR * max(0, today - last) / stability, DECAY);
  }

  void review(boolean good, int today, boolean preview, int distractor) {
    if (!good) {
      wrong = distractor;
      retry = 2;
      passed = 0;
    }
    // Immediate repetition can't postpone a due date or count as another success.
    if (good && (preview || last >= today || due > today)) return;
    if (good) {
      passed = min(2, passed + 1);
      retry = max(0, retry - 1);
    }
    int rating = good ? 3 : 1;
    double s = stability, d = difficulty, r = recall(today);
    if (s == 0) {
      stability = good ? 2.3065 : .212;
      difficulty = initial(rating);
    } else {
      if (today <= last) stability = s * exp(.5425 * (rating - 3 + .0912)) * pow(s, -.0658);
      else if (good)
        stability = s * (1 + exp(1.8722) * (11 - d) * pow(s, -.1666) * expm1((1 - r) * .796));
      else
        stability =
            min(
                s / exp(.5425 * .0912),
                1.4835 * pow(d, -.0614) * (pow(s + 1, .2629) - 1) * exp((1 - r) * 1.6483));
      difficulty = .001 * initial(4) + .999 * (d - 3.0194 * (rating - 3) * (10 - d) / 9);
    }
    difficulty = max(1, min(10, difficulty));
    stability = max(.001, min(36500, stability));
    last = today;
    due = today + (good ? (int) max(1, round(stability)) : 1);
  }

  String status(int day) {
    if (retry > 0) return "待纠正 · " + retry + " 次";
    if (passed == 0) return "待验证";
    return (passed == 2 ? "已巩固" : "已答对一次") + (day >= due ? " · 到期" : " · " + (due - day) + " 天后");
  }

  String save() {
    return stability
        + ","
        + difficulty
        + ","
        + last
        + ","
        + due
        + ","
        + passed
        + ","
        + wrong
        + ","
        + retry;
  }

  static Memory read(String data) {
    Memory m = new Memory();
    if (data.isEmpty()) return m;
    String[] p = data.split(",", -1);
    if (p.length != 7) throw new IllegalArgumentException();
    m.stability = Double.parseDouble(p[0]);
    m.difficulty = Double.parseDouble(p[1]);
    m.last = Integer.parseInt(p[2]);
    m.due = Integer.parseInt(p[3]);
    m.passed = Integer.parseInt(p[4]);
    m.wrong = Integer.parseInt(p[5]);
    m.retry = Integer.parseInt(p[6]);
    if (!(m.stability >= .001 && m.stability <= 36500 && m.difficulty >= 1 && m.difficulty <= 10)
        || m.last < 1
        || m.last > 1000000
        || m.due <= m.last
        || m.due > m.last + 36500
        || m.passed < 0
        || m.passed > 2
        || m.wrong < -1
        || m.wrong >= 46
        || m.retry < 0
        || m.retry > 2) throw new IllegalArgumentException();
    return m;
  }
}
