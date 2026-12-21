package ink.glance.study;

import java.util.*;

final class Learning {
  static int update(int score, boolean correct) {
    return Math.min(100, Math.max(0, score + (correct ? 20 : -30)));
  }

  static int weight(int seen, int score) {
    return seen == 0 ? 5 : Math.max(1, 11 - score / 9);
  }

  static int pick(List<Integer> available, int last, int[] weights, Random random) {
    List<Integer> list = new ArrayList<>(available);
    if (list.size() > 1) list.remove(Integer.valueOf(last));
    int total = 0;
    for (int i : list) total += weights[i];
    int n = random.nextInt(total);
    for (int i : list) if ((n -= weights[i]) < 0) return i;
    throw new IllegalStateException();
  }
}
