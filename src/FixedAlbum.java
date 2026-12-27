package ink.glance.study;

import android.app.AlertDialog;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore.Images.Media;
import android.widget.ProgressBar;
import java.io.*;
import java.util.*;

final class FixedAlbum {
  static final String ALBUM = "一瞥轮换";

  static String name(int j) {
    return String.format(Locale.ROOT, "Glance-%02d", j + 1);
  }

  static void menu(Main host) {
    Book b = host.b;
    boolean on = b.num("fixed", 0) == 1;
    List<String> labels = new ArrayList<>();
    labels.add(on ? b.pinned() ? "按当前掌握度刷新 15 张" : "改用当前课程同步 15 张" : "开启固定相册 · 15 张");
    if (on) labels.add("暂停同步 · 保留图片");
    labels.add("只导出一次到新相册");
    CharSequence[] items = labels.toArray(new String[0]);
    new AlertDialog.Builder(host)
        .setTitle("三星相册轮换 · " + (on ? "同步中" : "未同步"))
        .setItems(
            items,
            (d, j) -> {
              if (j == 0) confirm(host);
              else if (on && j == 1) {
                b.put("fixed", 0);
                b.wallBook().put("smartWalls", WallPicks.OFF);
                host.toast("已暂停，不再改写相册");
                host.wall();
              } else Gallery.choose(host);
            })
        .show();
  }

  static void confirm(Main host) {
    new AlertDialog.Builder(host)
        .setTitle("固定相册 · 实验功能")
        .setMessage(
            "首次创建「一瞥轮换」的 15 张照片，请在三星锁屏里全选一次。之后每组练习结束或离开应用时，按当前学习范围和掌握度更新原文件。薄弱项可能占多张。\n\n"
                + "会关闭一瞥直接换图。请勿在相册内编辑这些照片。部分 One UI 会缓存副本，仍需重新选择。")
        .setNegativeButton("取消", null)
        .setPositiveButton(
            "开始同步",
            (d, w) -> {
              if (host.b.num("mode", 0) != 0) host.rotate(0);
              host.b.set("wallCourse", host.b.courseId);
              host.b.put("fixed", 1);
              sync(host, true);
            })
        .show();
  }

  static void sync(Main host, boolean manual) {
    Book b = host.b;
    if (Build.VERSION.SDK_INT < 29 || b.num("fixed", 0) != 1 || host.io.isShutdown()) return;
    AlertDialog progress =
        manual
            ? new AlertDialog.Builder(host)
                .setTitle("正在同步固定相册")
                .setView(new ProgressBar(host))
                .setCancelable(false)
                .show()
            : null;
    host.io.execute(
        () -> {
          if (!manual && b.num("fixed", 0) != 1) return;
          String message;
          try {
            int changed = refresh(new Book(host, b.p.getString("wallCourse", Course.KANA)));
            b.set("fixedError", "");
            message =
                "本次更新 " + changed + " 张。请在「设置 → 壁纸和样式 → 更换壁纸 → 相册」选择「一瞥轮换」全部 15 张。已选择过可直接锁屏验证。";
          } catch (Exception e) {
            b.put("fixed", 0);
            b.put("smartWalls", 0);
            message = "已暂停同步。请检查空间或照片是否曾被编辑、移走或删除。重新开启可补建缺失照片，需重新选择。";
            b.set("fixedError", message);
          }
          String result = message;
          if (manual)
            host.ui(
                () -> {
                  progress.dismiss();
                  if (host.isFinishing()) return;
                  if (host.onWall) host.wall();
                  new AlertDialog.Builder(host)
                      .setTitle("一瞥轮换")
                      .setMessage(result)
                      .setPositiveButton("知道了", null)
                      .show();
                });
        });
  }

  static String digest(byte[] data) throws IOException {
    try {
      return android.util.Base64.encodeToString(
          java.security.MessageDigest.getInstance("SHA-256").digest(data),
          android.util.Base64.NO_WRAP);
    } catch (java.security.NoSuchAlgorithmException ex) {
      throw new IOException(ex);
    }
  }

  static boolean owned(ContentResolver cr, Uri uri, String file) throws IOException {
    try (Cursor c =
        cr.query(uri, new String[] {Media.DISPLAY_NAME, Media.RELATIVE_PATH}, null, null, null)) {
      if (c == null) throw new IOException();
      if (!c.moveToFirst()) return false;
      return file.equals(c.getString(0)) && ("Pictures/" + ALBUM + "/").equals(c.getString(1));
    }
  }

  static void write(ContentResolver cr, Uri uri, byte[] data) throws IOException {
    try (OutputStream out = cr.openOutputStream(uri, "wt")) {
      if (out == null) throw new IOException();
      out.write(data);
    }
  }

  static synchronized int refresh(Book b) throws IOException {
    ContentResolver cr = b.c.getContentResolver();
    int[] previous = new int[Slots.COUNT];
    int[] weights = new int[b.words.size()];
    for (int i = 0; i < weights.length; i++) weights[i] = b.weakness(i);
    for (int j = 0; j < previous.length; j++) previous[j] = b.num("slotIndex" + j, -1);
    int[] plan =
        Slots.plan(
            b.wallpaperRange("scope"),
            weights,
            previous,
            b.day().hashCode(),
            b.num("smartWalls", 0) != 0);
    int changed = 0;
    Map<Integer, byte[]> encoded = new HashMap<>();
    for (int j = 0; j < plan.length; j++) {
      if (b.num("fixed", 0) != 1 || !b.pinned()) break;
      int i = plan[j];
      String source = b.signature(i);
      String path = b.get("slotUri" + j, "");
      Uri uri = path.isEmpty() ? null : Uri.parse(path);
      String file = b.get("slotName" + j, name(j) + ".jpg");
      if (uri != null && !owned(cr, uri, file)) uri = null;
      if (uri != null && source.equals(b.get("slotSource" + j, ""))) continue;
      byte[] data = encoded.get(i);
      if (data == null) {
        data = b.prepare(i);
        encoded.put(i, data);
      }
      if (b.num("fixed", 0) != 1 || !b.pinned()) break;
      if (uri != null) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (InputStream in = cr.openInputStream(uri)) {
          if (in == null) throw new IOException();
          Provider.copy(in, buffer, 12 * 1024 * 1024);
        }
        byte[] old = buffer.toByteArray();
        if (!digest(old).equals(b.get("slotHash" + j, ""))) {
          b.set("slotUri" + j, "");
          throw new IOException("photo edited");
        }
        try {
          write(cr, uri, data);
        } catch (IOException failure) {
          write(cr, uri, old);
          throw failure;
        }
      } else {
        uri = Gallery.insert(cr, ALBUM, name(j), data);
        try (Cursor c = cr.query(uri, new String[] {Media.DISPLAY_NAME}, null, null, null)) {
          if (c == null || !c.moveToFirst()) throw new IOException();
          file = c.getString(0);
        }
      }
      b.p
          .edit()
          .putString("slotUri" + j, uri.toString())
          .putString("slotName" + j, file)
          .putInt("slotIndex" + j, i)
          .putString("slotSource" + j, source)
          .putString("slotHash" + j, digest(data))
          .commit();
      changed++;
    }
    return changed;
  }
}
