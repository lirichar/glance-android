package ink.glance.study;

import android.app.*;
import android.content.*;
import android.hardware.display.DisplayManager;
import android.os.*;
import android.view.Display;
import java.io.*;
import java.util.concurrent.*;

public class Rotation extends Service {
  static volatile boolean running;
  final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
  final Handler main = new Handler(Looper.getMainLooper());
  volatile Book book;
  volatile boolean reload;
  PowerManager power;
  volatile int generation;
  volatile int mode;
  boolean registered;
  ScheduledFuture<?> timer;
  // Only the serial worker touches the encoded image.
  byte[] prepared;
  String signature;
  int next = -1;
  volatile boolean due;

  // Main thread only. OFF, AOD and the later broadcast share one rotation.
  boolean requested;
  final DisplayManager.DisplayListener displayListener =
      new DisplayManager.DisplayListener() {
        public void onDisplayAdded(int id) {}

        public void onDisplayRemoved(int id) {}

        public void onDisplayChanged(int id) {
          if (id == Display.DEFAULT_DISPLAY && !requested && mode != 0 && dark()) request();
        }
      };

  final BroadcastReceiver receiver =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) {
            generation++;
            requested = false;
            main.removeCallbacks(warm);
            worker.execute(Rotation.this::prepare);
          } else if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) request();
        }
      };

  final Runnable warm = () -> worker.execute(this::prepare);
  final SharedPreferences.OnSharedPreferenceChangeListener updates =
      (prefs, key) -> {
        if (key != null && (key.equals("wallCourse") || key.startsWith("pack:"))) {
          generation++;
          reload = true;
          refresh();
          return;
        }
        if (key == null
            || key.startsWith("course:")
            || key.equals("role")
            || key.equals("last")
            || key.startsWith("layout2:")
            || key.startsWith("image:")
            || key.startsWith("art")
            || key.startsWith("jp")
            || key.startsWith("cn")
            || key.equals("studyHints")
            || key.equals("active")
            || key.equals("smartWalls")
            || key.equals("scope")
            || key.startsWith("seen")
            || key.startsWith("fs")
            || key.startsWith("retry")
            || key.startsWith("score")) refresh();
      };

  void refresh() {
    main.removeCallbacks(warm);
    if (mode != 0) main.postDelayed(warm, 180);
  }

  void prepare() {
    if (mode == 0) return;
    try {
      if (reload || !book.pinned()) {
        reload = false;
        book = new Book(this, book.p.getString("wallCourse", Course.KANA));
        prepared = null;
        next = -1;
      }
      java.util.List<Integer> options = book.wallpaperRange("active");
      if (next >= 0
          && (next != book.num("last", -1) || options.size() == 1)
          && prepared != null
          && signature.equals(book.signature(next))
          && options.contains(next)) return;
      prepared = null;
      next = book.choose(options);
      signature = book.signature(next);
      prepared = book.prepare(next);
    } catch (Exception e) {
      book.set("error", "下一张准备失败，请检查插画和轮换范围");
    }
  }

  int submit(WallpaperManager manager, byte[] data) throws IOException {
    return manager.setStream(
        new ByteArrayInputStream(data), null, false, WallpaperManager.FLAG_LOCK);
  }

  boolean dark() {
    Display d = getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
    if (d == null || power.isInteractive()) return false;
    int state = d.getState();
    return state == Display.STATE_OFF
        || state == Display.STATE_DOZE
        || state == Display.STATE_DOZE_SUSPEND;
  }

  boolean valid(int ticket) {
    return generation == ticket && mode != 0 && mode == book.num("mode", 0) && (mode == 1 || due);
  }

  void report(String msg) {
    book.set(
        "rotationResult",
        java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))
            + "  "
            + msg);
  }

  void request() {
    if (requested || mode == 0 || (mode != 1 && !due)) return;
    requested = true;
    android.util.Log.d("GlanceRotation", "off signal");
    int ticket = ++generation;
    long start = SystemClock.elapsedRealtime();
    PowerManager.WakeLock lock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Glance:lock");
    lock.setReferenceCounted(false);
    lock.acquire(6500);
    worker.execute(
        () -> {
          try {
            if (!valid(ticket)) {
              report("已亮屏或设置已更改，跳过");
              return;
            }
            // Repair a missing or stale frame, even if the last wake was very brief.
            prepare();
            if (prepared == null) {
              report("图片尚未就绪");
              return;
            }
            // Some devices send SCREEN_OFF before the fade to black completes.
            for (int attempt = 0; attempt < 65 && valid(ticket) && !dark(); attempt++) {
              Thread.sleep(attempt < 10 ? 16 : 40);
            }
            synchronized (Book.class) {
              WallpaperManager manager = WallpaperManager.getInstance(this);
              if (!valid(ticket) || !dark()) {
                report("未确认熄屏或已亮起，跳过");
                return;
              }
              if (!signature.equals(book.signature(next))
                  || !book.wallpaperRange("active").contains(next)) {
                report("布局已变化，等待下次熄屏");
                return;
              }
              long latency = SystemClock.elapsedRealtime() - start;
              if (!valid(ticket) || !dark()) return;
              android.util.Log.d("GlanceRotation", "submit after " + latency + "ms");
              if (submit(manager, prepared) == 0) throw new IOException();
              prepared = null;
              due = false;
              book.put("last", next);
              Scenes.mark(book, next, "lock");
              book.set("error", "");
              report(book.tag(next) + " · 熄屏信号后 " + latency + " ms 提交，系统已接收");
            }
            // Refill immediately, without waiting for the next SCREEN_ON.
            prepare();
          } catch (Exception e) {
            book.set("error", "系统更换失败，请检查壁纸权限或设备策略");
            report("更换失败");
          } finally {
            if (lock.isHeld()) lock.release();
          }
        });
  }

  public IBinder onBind(Intent i) {
    return null;
  }

  public int onStartCommand(Intent intent, int flags, int start) {
    generation++;
    if (book == null) {
      book = new Book(this, getSharedPreferences("book", 0).getString("wallCourse", Course.KANA));
      power = getSystemService(PowerManager.class);
    }
    mode = book.num("mode", 0);
    if (mode == 0) {
      stopSelf();
      return START_NOT_STICKY;
    }
    startForeground(
        1, Reminder.note(this, "rotation", "锁屏轮换", mode == 1 ? "确认熄屏即更换" : "定时到期后仅在熄屏时更换", 2));
    if (!registered) {
      IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
      filter.addAction(Intent.ACTION_SCREEN_ON);
      if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED);
      else registerReceiver(receiver, filter);
      getSystemService(DisplayManager.class).registerDisplayListener(displayListener, main);
      book.p.registerOnSharedPreferenceChangeListener(updates);
      registered = true;
      running = true;
    }
    requested = false;
    if (timer != null) timer.cancel(false);
    due = false;
    worker.execute(
        () -> {
          prepared = null;
          prepare();
        });
    if (mode != 1)
      timer =
          worker.scheduleWithFixedDelay(
              () ->
                  main.post(
                      () -> {
                        if (mode > 1) {
                          due = true;
                          if (!power.isInteractive()) request();
                        }
                      }),
              mode,
              mode,
              TimeUnit.MINUTES);
    return START_STICKY;
  }

  public void onDestroy() {
    running = false;
    generation++;
    mode = 0;
    main.removeCallbacksAndMessages(null);
    if (registered) {
      unregisterReceiver(receiver);
      getSystemService(DisplayManager.class).unregisterDisplayListener(displayListener);
      book.p.unregisterOnSharedPreferenceChangeListener(updates);
    }
    if (timer != null) timer.cancel(false);
    worker.shutdown();
    super.onDestroy();
  }
}
