package ink.glance.study;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.List;

final class Gallery {
  static void choose(Main host) {
    List<Integer> range = host.b.range("scope");
    if (Build.VERSION.SDK_INT < 29) {
      host.toast("批量导出需要 Android 10 或以上");
      return;
    }
    if (range.size() <= 15) {
      confirm(host, range);
      return;
    }
    String[] batches = new String[(range.size() + 14) / 15];
    for (int i = 0; i < batches.length; i++) {
      int end = Math.min(range.size(), (i + 1) * 15);
      batches[i] =
          "第 "
              + (i * 15 + 1)
              + " – "
              + end
              + " 张     "
              + host.b.tag(range.get(i * 15))
              + " 至 "
              + host.b.tag(range.get(end - 1));
    }
    new AlertDialog.Builder(host)
        .setTitle("选一组导出到相册")
        .setItems(
            batches,
            (d, i) -> confirm(host, range.subList(i * 15, Math.min(range.size(), (i + 1) * 15))))
        .show();
  }

  static void confirm(Main host, List<Integer> ids) {
    new AlertDialog.Builder(host)
        .setTitle("用三星相册设置锁屏")
        .setMessage(
            "将 "
                + ids.size()
                + " 张排好版的壁纸保存到新相册。导出后请在系统中选择这些图片。系统轮换不跟随掌握度或后续排版变化。"
                + (host.b.num("mode", 0) == 0 ? "" : "\n\n导出成功后会关闭一瞥自动轮换，避免覆盖系统设置。"))
        .setNegativeButton("取消", null)
        .setPositiveButton("保存到相册", (d, w) -> save(host, ids))
        .show();
  }

  static Uri insert(ContentResolver resolver, String album, String name, byte[] data)
      throws IOException {
    ContentValues v = new ContentValues();
    v.put(MediaStore.Images.Media.DISPLAY_NAME, name + ".jpg");
    v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
    v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/" + album);
    v.put(MediaStore.Images.Media.IS_PENDING, 1);
    Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
    if (uri == null) throw new IOException();
    try {
      try (OutputStream out = resolver.openOutputStream(uri)) {
        if (out == null) throw new IOException();
        out.write(data);
      }
      v.clear();
      v.put(MediaStore.Images.Media.IS_PENDING, 0);
      if (resolver.update(uri, v, null, null) != 1) throw new IOException();
      return uri;
    } catch (Exception e) {
      resolver.delete(uri, null, null);
      throw new IOException(e);
    }
  }

  static void save(Main host, List<Integer> ids) {
    String album =
        "一瞥-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date());
    ProgressBar bar = new ProgressBar(host, null, android.R.attr.progressBarStyleHorizontal);
    bar.setMax(ids.size());
    AlertDialog dialog =
        new AlertDialog.Builder(host)
            .setTitle("正在保存 " + ids.size() + " 张壁纸")
            .setView(bar)
            .setCancelable(false)
            .show();
    host.work(
        host.io,
        () -> {
          int count = 0;
          try {
            for (int i : ids) {
              if (host.isDestroyed()) return;
              insert(
                  host.getContentResolver(),
                  album,
                  String.format(Locale.ROOT, "%02d-", count + 1)
                      + (host.b.vocab() ? "word" : host.b.id(i)),
                  host.b.prepare(i));
              final int n = ++count;
              host.ui(() -> bar.setProgress(n));
            }
            host.ui(
                () -> {
                  dialog.dismiss();
                  if (host.b.num("mode", 0) != 0) host.rotate(0);
                  new AlertDialog.Builder(host)
                      .setTitle("已保存到「" + album + "」")
                      .setMessage("打开三星「设置 → 壁纸和样式 → 更换壁纸 → 相册」，选中刚保存的图片，设为锁定屏幕。\n\n保持一瞥自动轮换关闭。")
                      .setPositiveButton("知道了", null)
                      .show();
                });
          } catch (Exception e) {
            final int done = count;
            host.ui(
                () -> {
                  dialog.dismiss();
                  host.toast("已保存 " + done + " 张，导出中断。请检查相册和剩余空间。");
                });
          }
        });
  }
}
