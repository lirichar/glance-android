package ink.glance.study;

import java.util.*;

final class Slots {
  static final int COUNT = 15;

  // Systematic sampling keeps repeated slots close to their share of total weight.
  static int[] plan(List<Integer> scope, int[] weights, int[] previous, long seed) {
    return plan(scope, weights, previous, seed, false);
  }

  static int[] plan(
      List<Integer> scope, int[] weights, int[] previous, long seed, boolean includeAll) {
    List<Integer> order = new ArrayList<>(scope);
    Random rng = new Random(seed);
    Collections.shuffle(order, rng);
    int total = 0;
    for (int i : order) total += weights[i];
    if (total <= 0) throw new IllegalArgumentException("empty range");
    List<Integer> picks = new ArrayList<>();
    if (includeAll && scope.size() <= COUNT) picks.addAll(scope);
    int remaining = COUNT - picks.size();
    int n = 0, edge = weights[order.get(0)];
    double start = rng.nextDouble();
    for (int j = 0; j < remaining; j++) {
      double point = (j + start) * total / remaining;
      while (point >= edge) edge += weights[order.get(++n)];
      picks.add(order.get(n));
    }
    int[] result = new int[COUNT];
    Arrays.fill(result, -1);
    for (int j = 0; j < COUNT; j++)
      if (picks.remove(Integer.valueOf(previous[j]))) result[j] = previous[j];
    Collections.shuffle(picks, rng);
    for (int j = 0; j < COUNT; j++) if (result[j] < 0) result[j] = picks.remove(0);
    return result;
  }
}
