package ink.glance.study;

import static ink.glance.study.Main.*;

import android.app.AlertDialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;

final class KanaPage {
  final Main a;
  final Book b;
  int script;

  KanaPage(Main activity) {
    a = activity;
    b = a.b;
  }

  void chart() {
    chart(0);
  }

  void chart(int offset) {
    a.reset("KANA    /    46");
    a.heading("假名手册", "学习范围", () -> a.go(3));
    LinearLayout tabs = a.box(true);
    a.add(tabs);
    for (int j = 0; j < 3; j++) {
      int v = j;
      a.cell(
          tabs,
          a.action(
              new String[] {"平假名", "片假名", "对照"}[j],
              script == v,
              () -> {
                script = v;
                chart(a.scroll.getScrollY());
              }));
    }
    a.hint("轻点查字源和描写，长按听音。黑底为六向已掌握。");
    for (String row : Kana.ROWS) {
      LinearLayout line = a.box(true);
      a.add(line);
      for (char k : row.toCharArray()) {
        int i = Kana.ORDER.indexOf(k);
        if (i < 0) {
          a.cell(line, new View(a));
          continue;
        }
        String[] word = b.word(i);
        TextView t =
            a.action(
                script == 2 ? word[0] + " " + word[1] : word[script],
                b.solid(i) == 6,
                () -> {
                  chartY = a.scroll.getScrollY();
                  detail(i);
                });
        t.setTextSize(script == 2 ? 18 : 24);
        t.setPadding(0, a.dp(5), 0, a.dp(5));
        t.setOnLongClickListener(
            v -> {
              a.voice.play(i, 0);
              return true;
            });
        t.setContentDescription(t.getText() + "  " + word[2] + "  掌握度 " + b.level(i) + "%");
        a.cell(line, t);
      }
    }
    int ticket = a.epoch;
    if (offset > 0)
      a.scroll.post(
          () -> {
            if (a.epoch == ticket) a.scroll.scrollTo(0, offset);
          });
  }

  int chartY;

  void detail(int i) {
    a.reset("KANA    /    " + (i + 1) + " of 46");
    a.backPage = () -> chart(chartY);
    String[] w = b.word(i);
    a.heading("假名手册", "返回音表", a.backPage);
    card(i);
    a.heading(w[3].equals(w[6]) ? w[3] : w[3] + "  ·  " + w[6], w[5], () -> a.voice.play(i, 4));
    a.text(w[4] + "    " + b.kana(i));
    a.text(w[7]);
    a.hint(w[8]);
    a.pair("▷  听单词", () -> a.voice.play(i, 4), "▷  听例句", () -> a.voice.play(i, 7));
    a.gap();
    a.pair("←  上一个", () -> detail((i + 45) % 46), "下一个  →", () -> detail((i + 1) % 46));
    a.heading("已巩固 " + b.solid(i) + " / 6", "跨天到期复测", null);
    for (int m : Memory.MODES) {
      Memory c = b.card(i, m);
      a.entry(
          3,
          Memory.LABEL[m],
          c.status(b.today()),
          () -> {
            a.tab = 1;
            a.begin(java.util.Collections.singletonList(i), m);
          });
      if (c.wrong >= 0 && c.retry > 0) a.hint("上次误选    " + b.word(c.wrong)[Memory.COLUMN[m]]);
    }
    a.voice.play(i, 0);
  }

  void card(int i) {
    String[] w = b.word(i);
    LinearLayout panel = a.box(false);
    panel.setBackground(a.paper(0xfff7f7f6, 0xffededeb));
    panel.setPadding(a.dp(8), a.dp(10), a.dp(8), a.dp(8));
    a.add(panel);
    LinearLayout glyphs = a.box(true);
    panel.addView(glyphs);
    for (int j = 0; j < 2; j++) {
      boolean kat = j == 1;
      LinearLayout side = a.box(false);
      a.cell(glyphs, side);
      side.setGravity(Gravity.CENTER);
      TextView glyph = a.label(w[j], 58, INK);
      glyph.setTypeface(Typeface.SERIF);
      side.addView(a.label(kat ? "片假名" : "平假名", 12, MUTE));
      side.addView(glyph);
      side.addView(a.label(Kana.origin(i, kat), 13, MUTE));
      side.setOnClickListener(v -> a.voice.play(i, 0));
    }
    LinearLayout tools = a.box(true);
    panel.addView(tools);
    a.cell(tools, a.action("▷   " + w[2], true, () -> a.voice.play(i, 0)));
    a.cell(tools, a.action("描一遍", false, () -> trace(i, script == 1 ? 1 : 0)));
    a.text(Kana.tip(i));
  }

  void trace(int i, int initial) {
    String[] w = b.word(i);
    LinearLayout box = a.box(false);
    box.setPadding(a.dp(16), a.dp(10), a.dp(16), a.dp(8));
    box.addView(a.label("描写   /   " + w[2] + "     ·     沿浅灰字形书写", 15, INK));
    Pad pad = new Pad(a);
    LinearLayout tabs = a.box(true);
    box.addView(tabs);
    box.addView(
        pad, -1, Math.min(a.dp(272), a.getResources().getDisplayMetrics().heightPixels / 3));
    TextView[] letters = new TextView[2];
    for (int j = 0; j < 2; j++) {
      int z = j;
      letters[j] =
          a.action(
              w[j],
              false,
              () -> {
                pad.letter = w[z];
                pad.clear();
                for (int n = 0; n < 2; n++) {
                  letters[n].setTextColor(n == z ? WHITE : INK);
                  letters[n].setBackground(a.paper(n == z ? INK : WHITE, 0xffdddddd));
                }
              });
      a.cell(tabs, letters[j]);
    }
    letters[initial].performClick();
    LinearLayout ops = a.box(true);
    box.addView(ops);
    a.cell(ops, a.action("重写", false, pad::clear));
    a.cell(ops, a.action("听音", false, () -> a.voice.play(i, 0)));
    TextView hide = a.action("隐藏字帖", false, () -> {});
    hide.setOnClickListener(
        v -> {
          pad.ghost = !pad.ghost;
          hide.setText(pad.ghost ? "隐藏字帖" : "显示字帖");
          pad.invalidate();
        });
    a.cell(ops, hide);
    new AlertDialog.Builder(a).setView(box).setPositiveButton("完成", null).show();
  }

  static final class Pad extends View {
    final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path ink = new Path();
    String letter;
    boolean ghost = true;

    Pad(Main a) {
      super(a);
      setBackgroundColor(0xfffafafa);
    }

    void clear() {
      ink.reset();
      invalidate();
    }

    protected void onDraw(Canvas c) {
      float x = getWidth() / 2f, y = getHeight() / 2f;
      pen.setColor(0xffe4e4e4);
      pen.setStrokeWidth(1);
      c.drawLine(x, 0, x, 2 * y, pen);
      c.drawLine(0, y, 2 * x, y, pen);
      pen.setStyle(Paint.Style.FILL);
      pen.setTextSize(Math.min(x, y) * 1.62f);
      pen.setTextAlign(Paint.Align.CENTER);
      pen.setColor(0xffdddddd);
      if (ghost) c.drawText(letter, x, y - (pen.ascent() + pen.descent()) / 2, pen);
      pen.setStyle(Paint.Style.STROKE);
      pen.setStrokeCap(Paint.Cap.ROUND);
      pen.setStrokeJoin(Paint.Join.ROUND);
      pen.setColor(INK);
      pen.setStrokeWidth(Math.min(x, y) * .07f);
      c.drawPath(ink, pen);
    }

    public boolean onTouchEvent(MotionEvent e) {
      float x = e.getX(), y = e.getY();
      if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
        ink.moveTo(x, y);
        ink.lineTo(x + .1f, y);
      } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE
          || e.getActionMasked() == MotionEvent.ACTION_UP) {
        for (int j = 0; j < e.getHistorySize(); j++)
          ink.lineTo(e.getHistoricalX(j), e.getHistoricalY(j));
        ink.lineTo(x, y);
      }
      invalidate();
      return true;
    }
  }
}
