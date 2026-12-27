package ink.glance.study;

import java.io.*;
import java.nio.file.*;
import java.util.*;

// Offline experiment, separate from the app and user records. Compile together with
// src/Memory.java.
public class Trial {
  static final int CAP = 5, DAYS = 180;

  enum Plan {
    CURRENT,
    BLOCK,
    MIX
  }

  final Plan plan;
  final int size, seed, error;
  final Random shuffle, answers;
  final Memory[][] cards = new Memory[46][10];
  final int[] seen = new int[46], last = new int[46];
  int day;

  Trial(int size, int seed, int error, Plan plan) {
    this.plan = plan;
    this.size = size;
    this.seed = seed;
    this.error = error;
    shuffle = new Random(seed);
    answers = new Random(10000 + seed);
    for (int i = 0; i < size; i++) for (int m : Memory.MODES) cards[i][m] = new Memory();
  }

  int hits(int i) {
    int sum = 0;
    for (int m : Memory.MODES) sum += cards[i][m].passed;
    return sum;
  }

  int due(int i) {
    int min = Integer.MAX_VALUE;
    for (int m : Memory.MODES) min = Math.min(min, cards[i][m].due);
    return min;
  }

  boolean retry(int i) {
    for (int m : Memory.MODES) if (cards[i][m].retry > 0) return true;
    return false;
  }

  // Same priorities as Book.nextSkill. A newly introduced direction has no scheduled due date.
  int skill(int i) {
    int best = -1, selected = -1;
    for (int j = 0; j < 6; j++) {
      int m = Memory.MODES[(seen[i] + j) % 6];
      Memory c = cards[i][m];
      if (c.due > day) continue;
      int score = c.retry > 0 ? 500 : c.last > 0 ? 300 + (int) (100 * (1 - c.recall(day))) : 200;
      if (score > best) {
        selected = m;
        best = score;
      }
    }
    return selected;
  }

  int oldest(int i, boolean mistakes) {
    int date = Integer.MAX_VALUE;
    for (int m : Memory.MODES) {
      Memory c = cards[i][m];
      if (c.last > 0 && c.due <= day && (!mistakes || c.retry > 0)) date = Math.min(date, c.due);
    }
    return date;
  }

  List<Integer> select() {
    List<Integer> q = new ArrayList<>();
    for (int i = 0; i < size; i++) if (seen[i] > 0 && due(i) <= day) q.add(i);
    Collections.shuffle(q, shuffle);
    q.sort(
        Comparator.<Integer>comparingInt(i -> retry(i) ? 0 : 1)
            .thenComparingInt(this::due)
            .thenComparingInt(this::hits));
    if (plan == Plan.BLOCK && day % 2 == 0) q.sort(Comparator.comparingInt(i -> i / 5));
    if (plan != Plan.MIX) return q.subList(0, Math.min(q.size(), CAP));
    // Four slots for early pairs, three for due errors / overdue items, one for coverage.
    List<Integer> out = new ArrayList<>();
    for (int j = 0; j < 8 && !q.isEmpty(); j++) {
      Comparator<Integer> priority;
      if (j < 4)
        priority =
            Comparator.<Integer>comparingInt(i -> hits(i) == 12 ? Integer.MAX_VALUE : i / 2)
                .thenComparingInt(i -> last[i]);
      else if (j < 7)
        priority =
            Comparator.<Integer>comparingInt(i -> oldest(i, true))
                .thenComparingInt(i -> oldest(i, false))
                .thenComparingInt(i -> last[i]);
      else priority = Comparator.comparingInt(i -> last[i]);
      if (q.stream().anyMatch(i -> day - last[i] >= 10))
        priority = Comparator.comparingInt(i -> last[i]);
      Integer pick = Collections.min(q, priority);
      out.add(pick);
      q.remove(pick);
    }
    return out;
  }

  void run(PrintWriter file) {
    for (day = 1; day <= DAYS; day++) {
      List<Integer> picks = select();
      boolean[][] tested = new boolean[size][10];
      int core = 0, wrong = 0, lateError = 0;
      for (int i : picks) {
        // MIX asks one direction per distinct kana, followed by up to two separate spellings.
        for (int step = 0; step < (plan == Plan.MIX ? 1 : 2); step++) {
          boolean good = answers.nextInt(100) >= error;
          if (!good) wrong++;
          if (step == 1 && (plan == Plan.CURRENT || day % 3 == 0)) continue;
          int m = skill(i);
          if (m < 0) {
            if (step == 0) throw new AssertionError();
            continue;
          }
          Memory c = cards[i][m];
          if (tested[i][m] || c.due > day || c.last == day) throw new AssertionError();
          tested[i][m] = true;
          c.review(good, day, false, -1);
          seen[i]++;
          core++;
        }
        last[i] = day;
      }
      for (int i = (day - 1) * CAP; i < Math.min(day * CAP, size); i++) {
        last[i] = day;
        for (int m : new int[] {5, 2}) {
          cards[i][m].review(true, day, true, -1);
          seen[i]++;
        }
      }
      int known = 0, solid = 0, covered = 0, behind = 0, backlog = 0, misses = 0, maxGap = 0;
      for (int i = 0; i < size; i++) {
        if (seen[i] == 0) continue;
        if (hits(i) == 12) known++;
        if (hits(i) < 12 && due(i) <= day) maxGap = Math.max(maxGap, day - last[i]);
        for (int m : Memory.MODES) {
          Memory c = cards[i][m];
          if (c.passed == 2) solid++;
          if (c.last > 0) covered++;
          if (c.retry > 0) misses++;
          if (c.last > 0 && c.due <= day) {
            backlog++;
            if (c.retry > 0) lateError = Math.max(lateError, day - c.due);
            behind = Math.max(behind, day - c.due);
          }
        }
      }
      int count = picks.size() * 2;
      if (plan == Plan.MIX) {
        int spell = Math.min(2, picks.size());
        count = picks.size() + spell;
        for (int p = 0; p < spell; p++) if (answers.nextInt(100) < error) wrong++;
      }
      if (count > 10 || core > count) throw new AssertionError();
      file.println(
          plan + "," + size + "," + seed + "," + error + "," + day + "," + known + "," + solid + ","
              + covered + "," + backlog + "," + behind + "," + misses + "," + maxGap + "," + count
              + "," + core + "," + wrong + "," + lateError);
    }
  }

  public static void main(String[] args) throws Exception {
    try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(Paths.get(args[0])))) {
      out.println(
          "plan,size,seed,error,day,mastered,solid,covered,backlog,late,unresolved,waiting,questions,core,wrong,lateError");
      for (Plan plan : Plan.values())
        for (int n : new int[] {5, 15, 46})
          for (int err : new int[] {0, 10})
            for (int seed = 1; seed <= 30; seed++) new Trial(n, seed, err, plan).run(out);
    }
  }
}
