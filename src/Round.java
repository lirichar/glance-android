package ink.glance.study;

import java.util.*;

// A checkpoint stores kana instead of array positions so a course update can reorder lessons.
final class Round {
  final List<Integer> questions;
  final int position, correct;

  Round(List<Integer> list, int pos, int hits) {
    questions = list;
    position = pos;
    correct = hits;
  }

  static String save(String date, String scope, String keys, int pos, int hits) {
    return date + "|" + scope + "|" + keys + "|" + pos + "|" + hits;
  }

  static Round read(String data, String date, String scope, String alphabet) {
    String[] fields = data.split("[|]", -1);
    if (fields.length != 5
        || !date.equals(fields[0])
        || !scope.equals(fields[1])
        || fields[2].length() > 5) return null;
    List<Integer> ids = new ArrayList<>();
    for (char c : fields[2].toCharArray()) {
      int idx = alphabet.indexOf(c);
      if (idx < 0 || scope.indexOf(c) < 0 || ids.contains(idx)) return null;
      ids.add(idx);
    }
    try {
      int pos = Integer.parseInt(fields[3]), hits = Integer.parseInt(fields[4]);
      if (pos < 0 || pos >= ids.size() || hits < 0 || hits > pos) return null;
      return new Round(ids, pos, hits);
    } catch (NumberFormatException bad) {
      return null;
    }
  }

  static List<Integer> options(List<String> labels, int target, Random random) {
    List<Integer> all = new ArrayList<>(), result = new ArrayList<>();
    for (int j = 0; j < labels.size(); j++) all.add(j);
    Collections.shuffle(all, random);
    Set<String> used = new HashSet<>();
    used.add(labels.get(target));
    result.add(target);
    for (int j : all)
      if (used.add(labels.get(j))) {
        result.add(j);
        if (result.size() == 4) break;
      }
    Collections.shuffle(result, random);
    return result;
  }

  static int remaining(int last, boolean correct) {
    return correct ? Math.max(0, last - 1) : 2;
  }
}
