package ink.glance.study;

import java.util.*;

// Shared by the offline experiment and Android. The caller supplies the eligible kana in
// existing error / due / level order, with ties shuffled.
final class ReviewPlan {
  static final int LIMIT = 8;

  static final class Candidate {
    final int id, pair, last, mistake, due;

    Candidate(int id, int order, int last, Memory[] cards, int day) {
      this.id = id;
      this.last = last;
      int hits = 0, wrong = Integer.MAX_VALUE, old = Integer.MAX_VALUE;
      for (int m : Memory.MODES) {
        Memory c = cards[m];
        hits += c.passed;
        if (c.last > 0 && c.due <= day) {
          old = Math.min(old, c.due);
          if (c.retry > 0) wrong = Math.min(wrong, c.due);
        }
      }
      pair = hits == 12 ? Integer.MAX_VALUE : order / 2;
      mistake = wrong;
      due = old;
    }
  }

  static List<Integer> mixed(List<Candidate> candidates, int day) {
    List<Candidate> q = new ArrayList<>(candidates);
    Comparator<Candidate> waiting = Comparator.comparingInt(c -> c.last);
    Comparator<Candidate> focus =
        Comparator.<Candidate>comparingInt(c -> c.pair).thenComparing(waiting);
    Comparator<Candidate> urgent =
        Comparator.<Candidate>comparingInt(c -> c.mistake)
            .thenComparingInt(c -> c.due)
            .thenComparing(waiting);
    List<Integer> out = new ArrayList<>();
    while (!q.isEmpty() && out.size() < LIMIT) {
      Candidate oldest = Collections.min(q, waiting);
      Candidate pick =
          day - oldest.last >= 10 || out.size() == 7
              ? oldest
              : Collections.min(q, out.size() < 4 ? focus : urgent);
      q.remove(pick);
      out.add(pick.id);
    }
    return out;
  }

  // Break ties by question position. Error and due priorities still take precedence.
  static int reviewSkill(Memory[] cards, int seen, int day, int index, boolean mixed, int exclude) {
    return skill(cards, seen + index * (mixed ? 1 : 2), day, exclude, false);
  }

  static int skill(Memory[] cards, int seen, int day, int exclude, boolean errors) {
    int best = -1, selected = -1;
    for (int j = 0; j < Memory.MODES.length; j++) {
      int m = Memory.MODES[(seen + j) % Memory.MODES.length];
      if (m == exclude) continue;
      Memory c = cards[m];
      int priority =
          c.retry > 0 && (errors || c.due <= day)
              ? 500
              : c.last > 0 && c.due <= day
                  ? 300 + (int) (100 * (1 - c.recall(day)))
                  : c.last == 0 ? 200 : Math.max(0, 100 - (c.due - day));
      if (priority > best) {
        best = priority;
        selected = m;
      }
    }
    return selected;
  }
}
