package ink.glance.study;

final class Club {
  static final int COUNT = 46;
  static final String[] NAMES = {"白石栞", "雨宫澪", "桐原千夏"};
  static final String[] MOTTOS = {"把容易混淆的词放进一句话里。", "先看画面，再试着说出那个词。", "跟着节拍，听清每一个长短音。"};

  static int index(String name) {
    for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return i;
    return -1;
  }

  static String stage(int count) {
    return count < 3 ? "初识" : count < 10 ? "熟悉" : "亲近";
  }

  static String sample(String role, int i) {
    int r = index(role);
    return r < 0 || i < 0 || i >= COUNT ? "" : "study-" + r + "-" + i + (i < 3 ? ".png" : ".jpg");
  }

  static String format(String template, String scene, String action, int sessions) {
    String expression =
        sessions < 3 ? "专注地示范，神态自然" : sessions < 10 ? "带着默契的微笑，目光柔和" : "像在熟悉的朋友面前一样放松，露出真挚笑容";
    String result =
        template
            .replace("{scene}", scene)
            .replace("{action}", action)
            .replace("{expression}", expression);
    if (!template.contains("{scene}")) result += "\n" + scene;
    return result;
  }
}
