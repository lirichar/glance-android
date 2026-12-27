package ink.glance.study;

import android.view.*;
import android.widget.*;
import java.util.*;

final class WordQuiz {
  final Main a;
  final Book b;

  WordQuiz(Main a) {
    this.a = a;
    b = a.b;
  }

  void feature(int i) {
    FrameLayout art = new FrameLayout(a);
    art.setBackground(a.paper(0xfff5f5f4, 0xffeeeeee));
    art.setClipToOutline(true);
    if (!b.art(i).isEmpty()) a.portrait(art, i, false);
    else {
      TextView label = a.label(b.tag(i), 30, Main.INK);
      label.setGravity(Gravity.CENTER);
      art.addView(label, -1, -1);
    }
    art.setOnClickListener(v -> a.voice.play(i, 4));
    art.setContentDescription("朗读单词");
    a.page.addView(art, -1, a.dp(164));
  }

  void card(int i) {
    String[] w = b.word(i);
    feature(i);
    a.heading(w[3], "听单词", () -> a.voice.play(i, 4)).setTextSize(24);
    if (!w[4].isEmpty()) a.hint(w[4]);
    a.text(w[6]);
    a.gap();
    if (!w[7].isEmpty()) {
      a.heading(w[7], "听例句", () -> a.voice.play(i, 7)).setTextSize(16);
      a.hint(w[8]);
    }
    a.gap();
  }

  void ask(Lesson.Task task) {
    int i = task.i, m = task.skill;
    if (task.introduce) {
      a.reset("认识新词    " + (a.lesson.questions.indexOf(i) + 1) + " / " + a.lesson.questions.size());
      card(i);
      a.button(
          "开始答题",
          true,
          () -> {
            task.introduce = false;
            a.checkpoint();
            a.question();
          });
      return;
    }
    a.activeMode = m;
    a.accepting = true;
    int n = a.lesson.basePosition();
    a.reset(
        task.recall
            ? "隔题回想"
            : (a.mode == -1 ? "新课" : a.mode == -2 ? "复习" : "专项")
                + "    "
                + (n + 1)
                + " / "
                + a.lesson.baseCount());
    a.meter(n, a.lesson.baseCount());
    a.space(22);
    a.instruction = a.label(b.direction(m), 17, Main.INK);
    a.instruction.setGravity(Gravity.CENTER);
    a.add(a.instruction);
    int cue = m == 2 ? 3 : 6, ans = m == 2 ? 6 : 3;
    String[] w = b.word(i);
    TextView prompt = a.label(w[cue], w[cue].length() > 15 ? 24 : 34, Main.INK);
    prompt.setMinHeight(a.dp(126));
    prompt.setGravity(Gravity.CENTER);
    a.add(prompt);
    List<Integer> options = new ArrayList<>(), pool = b.range("scope");
    Collections.shuffle(pool);
    Set<Integer> included = new HashSet<>(pool);
    for (int j = 0; j < b.words.size() && pool.size() < 60; j++) if (included.add(j)) pool.add(j);
    Set<String> used = new HashSet<>();
    used.add(w[ans]);
    options.add(i);
    for (int j : pool) {
      String[] other = b.word(j);
      if (!w[cue].equals(other[cue]) && used.add(other[ans])) options.add(j);
      if (options.size() >= 4) break;
    }
    if (options.size() == 1) {
      a.button(
          "揭晓答案",
          true,
          () -> {
            a.reset("回想单词");
            a.instruction = a.label("你想起来了吗？", 16, Main.INK);
            a.add(a.instruction);
            card(i);
            a.pair(
                "没想起", () -> a.answer(i, false, m, ""), "想起来了", () -> a.answer(i, true, m, w[ans]));
          });
      return;
    }
    Collections.shuffle(options);
    if (task.slot >= 0 && task.slot < options.size() && options.get(task.slot) == i)
      Collections.swap(options, task.slot, (task.slot + 1) % options.size());
    task.slot = options.indexOf(i);
    for (int j : options) {
      String label = b.word(j)[ans];
      a.btn(label, () -> a.answer(i, i == j, m, label));
    }
    a.btn("想不起来", () -> a.answer(i, false, m, ""));
  }
}
