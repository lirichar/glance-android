package ink.glance.study;

import java.util.*;

final class Kana {
  static final String[] ROWS = {
    "あいうえお", "かきくけこ", "さしすせそ", "たちつてと", "なにぬねの", "はひふへほ", "まみむめも", "や ゆ よ", "らりるれろ", "わ   を",
    "ん    "
  };
  static final String H = "安以宇衣於加幾久計己左之寸世曽太千川天止奈仁奴祢乃波比不部保末美武女毛也由與良利留礼呂和遠无";
  static final String K = "阿伊宇江於加幾久介己散之須世曽多千州天止奈二奴祢乃八比不部保末三牟女毛也由與良利流礼呂和乎―";
  static final String ORDER = String.join("", ROWS).replace(" ", "");

  static String origin(int i, boolean katakana) {
    if (katakana && i == 45) return "ン  ·  拨音符号演变说";
    return (katakana ? K : H).charAt(i)
        + "  →  "
        + (char) (ORDER.charAt(i) + (katakana ? 96 : 0))
        + (i == 17 || i == 45 ? "  (一说)" : "");
  }

  static String tip(int i) {
    switch (ORDER.charAt(i)) {
      case 'あ':
        return "张口发 a。留意「あ」右下的回环，和「お」右上的点。";
      case 'い':
        return "嘴角稍向两侧展开。い 左边长，右边短。";
      case 'う':
        return "嘴唇自然放松，不用像普通话的 ū 那样向前噘。";
      case 'え':
        return "嘴角略向两侧拉，发一个短而清楚的 e。";
      case 'お':
        return "轻轻拢圆嘴唇。お 和助词 を 的读音相同。";
      case 'き':
        return "手写时，き 下方的弧线可以和上半部分断开。";
      case 'し':
      case 'つ':
        return "シ 的两点上下排，长笔向右上挑。ツ 的两点左右排，长笔向左下落。";
      case 'そ':
      case 'ん':
        return "ソ 的长笔向左下落，ン 的长笔向右上挑。ん 单独占一拍。";
      case 'ち':
        return "记作 chi。和 さ 对照看，下面的弧线朝向相反。";
      case 'ね':
      case 'れ':
      case 'わ':
        return "ね 右下打圈，れ 末笔向外挑，わ 右边是大弧线。";
      case 'ぬ':
      case 'め':
        return "ぬ 右下有个小圈，め 没有。";
      case 'は':
      case 'ほ':
        return "は 右边一横，ほ 右边两横。は 作主题助词时读 wa。";
      case 'へ':
        return "へ 和 ヘ 外形很接近。作方向助词时读 e。";
      case 'ふ':
        return "上下唇轻轻靠近吹气，上齿不咬下唇。";
      case 'を':
        return "を 常用来标记动作的对象。本を読む 中读 o，输入也可用 wo。";
      case 'か':
        return "か 的右边多一点。把它和像「力」的 カ 放在一起看。";
      case 'く':
        return "く 像一个向左的尖角，ク 右上多一个折角。";
      case 'け':
        return "け 的右边有一横。和 は 比一比，け 下面不打圈。";
      case 'こ':
        return "こ 上下两笔分开，コ 的上横和右竖连在一起。";
      case 'さ':
        return "さ 上面一横，き 上面两横。先数横线再读。";
      case 'す':
        return "す 中间绕一圈，尾巴向下。听「すし」的第一拍。";
      case 'せ':
        return "せ 中间有一条长横线。对照「世」找交叉的位置。";
      case 'た':
        return "た 左边像十字，右边像小小的 こ。";
      case 'て':
        return "て 像一横接弯钩。手（て）这个词只占一拍。";
      case 'と':
        return "と 上面有一小笔，下面是一道弧线。ト 的短笔在右。";
      case 'な':
        return "な 和 た 左边相似，な 的右下有一个小圈。";
      case 'に':
        return "に 左边一竖，右边像 こ。ニ 看起来像汉字「二」。";
      case 'の':
        return "の 从里面往外绕一圈，ノ 则只留一道斜撇。";
      case 'ひ':
        return "ひ 像一个开口的袋子。听「ひ」时嘴角稍微展开。";
      case 'ま':
        return "ま 两横穿过一竖，下端打圈。对照 ほ，左边少一竖。";
      case 'み':
        return "み 左下有圈。ミ 像倾斜的「三」，三笔各自分开。";
      case 'む':
        return "む 左下绕圈，右上有点。ム 像「牟」的上半部。";
      case 'も':
        return "も 两横穿过弯钩，底部向右弯。试着连读两拍 も・も。";
      case 'や':
        return "や 右上有短笔。ヤ 的长斜线穿过横折。";
      case 'ゆ':
        return "ゆ 右边绕出大圈，中间有一笔从上往下穿过。";
      case 'よ':
        return "よ 右侧有短横。ヨ 像反过来的大写 E。";
      case 'ら':
        return "ら 上面一点，下面向右绕弯。ラ 的两横分开写。";
      case 'り':
        return "り 的右笔更长，末端向左收。看 リ 时也找这条长笔。";
      case 'る':
        return "る 和 ろ 的开头相似，る 在右下多打一个小圈。";
      case 'ろ':
        return "ろ 下方不打圈。ロ 像方框，和汉字「口」很像。";
      default:
        return "先听单音，再听例词。找一找这个音在词里的位置。";
    }
  }

  static boolean matches(String key, String answer) {
    String s = answer.trim().toLowerCase(Locale.ROOT);
    return key.equals(s)
        || (key.equals("shi") && s.equals("si"))
        || (key.equals("chi") && s.equals("ti"))
        || (key.equals("tsu") && s.equals("tu"))
        || (key.equals("fu") && s.equals("hu"))
        || (key.equals("n") && s.equals("nn"));
  }

  static boolean scheduled(int due, int today, boolean early) {
    return early ? due > today : due <= today;
  }

  static int interval(int score) {
    return score >= 100 ? 14 : score >= 80 ? 7 : score >= 60 ? 4 : score >= 40 ? 2 : 1;
  }

  static int mode(int pos, int seen, boolean fresh) {
    return fresh
        ? new int[] {0, 5, 2}[pos % 3]
        : new int[] {5, 2, 6, 1, 0, 3}[(pos + Math.max(0, seen - 1)) % 6];
  }

  static List<Integer> choices(
      List<String[]> words, List<Integer> scope, int i, int m, Random random) {
    int c = new int[] {2, 3, 1, 6, 0, 0}[m];
    List<Integer> near = new ArrayList<>(scope), all = new ArrayList<>();
    for (int j = 0; j < words.size(); j++) all.add(j);
    Collections.shuffle(near, random);
    Collections.shuffle(all, random);
    near.addAll(all);
    List<Integer> result = new ArrayList<>();
    result.add(i);
    Set<String> used = new HashSet<>();
    used.add(words.get(i)[m == 5 ? 2 : c]);
    for (int j : near)
      if (used.add(words.get(j)[m == 5 ? 2 : c])) {
        result.add(j);
        if (result.size() == 4) break;
      }
    Collections.shuffle(result, random);
    return result;
  }
}
