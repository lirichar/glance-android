package ink.glance.study;

import java.util.*;

// Build one stable list for preview, direct rotation and the fixed album. No learning writes.
final class WallPicks {
  static final int OFF = 0, SCOPE = 1, HISTORY = 2, LIMIT = 8;
  final List<Integer> ids = new ArrayList<>();
  final Map<Integer, String> reasons = new HashMap<>();
  boolean hasHistory;

  static final class Item {
    final int id;
    int group, date = Integer.MAX_VALUE, progress;
    String reason;

    Item(int i) {
      id = i;
    }
  }

  WallPicks(Book b, int source) {
    int day = b.today();
    String today = b.day();
    List<Integer> scope = b.range("scope");
    List<Item> all = new ArrayList<>();
    int started = 0;
    for (int i = 0; i < b.words.size(); i++) {
      String key = b.id(i);
      boolean seen = b.num("seen" + key, 0) > 0;
      if (!scope.contains(i)) {
        if (!seen) continue;
        hasHistory = true;
        if (source != HISTORY) continue;
      }
      Item item = new Item(i);
      all.add(item);
      if (!seen) {
        item.group = 4;
        item.reason = "新课预习";
        continue;
      }
      started++;
      int retry = -1, due = -1, solid = 0;
      Memory[] cards = b.skills(i);
      for (int m : Memory.MODES) {
        Memory c = cards[m];
        item.progress += c.passed;
        if (c.passed == 2) solid++;
        if (c.retry > 0 && (retry < 0 || c.due < cards[retry].due)) retry = m;
        if (c.last > 0 && (due < 0 || c.due < cards[due].due)) due = m;
      }
      if (due >= 0) item.date = cards[due].due;
      if (retry >= 0) {
        item.group = 0;
        item.date = cards[retry].due;
        item.reason = "易错 · " + Memory.LABEL[retry];
      } else if (b.get("first" + key, "").equals(today)) {
        item.group = 1;
        item.reason = "今天新学";
      } else if (due >= 0 && item.date <= day) {
        item.group = 2;
        item.reason = "到期 · " + Memory.LABEL[due];
      } else if (solid < 6) {
        item.group = 3;
        int next = ReviewPlan.skill(cards, b.num("seen" + key, 0), day, -1, false);
        item.reason = "待巩固 · " + Memory.LABEL[next];
      } else {
        item.group = 5;
        item.reason = "已掌握 · " + (item.date - day) + " 天后复习";
      }
    }
    all.sort(
        Comparator.comparingInt((Item x) -> x.group)
            .thenComparingInt(x -> x.group == 3 ? x.progress : x.date)
            .thenComparingInt(x -> x.progress)
            .thenComparingInt(x -> x.id));
    int previews = 0;
    boolean masteredOnly = !all.isEmpty() && all.get(0).group == 5;
    for (Item item : all) {
      if (item.group == 4 && ++previews > (started == 0 ? 5 : 2)) continue;
      if (item.group == 5 && !masteredOnly) break;
      ids.add(item.id);
      reasons.put(item.id, item.reason);
      if (ids.size() == (masteredOnly ? 2 : LIMIT)) break;
    }
  }
}
