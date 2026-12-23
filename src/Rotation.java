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
  Book book;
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

  final BroadcastReceiver receiver =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) {
            generation++;
            refresh();
          } else if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) request();
        }
      };

  final Runnable warm = () -> worker.execute(this::prepare);
  final SharedPreferences.OnSharedPreferenceChangeListener updates =
      (prefs, key) -> {
        if (key == null
            || key.equals("role")
            || key.equals("last")
            || key.startsWith("layout2:")
            || key.startsWith("image:")
            || key.startsWith("art")
            || key.startsWith("jp")
            || key.startsWith("cn")
            || key.startsWith("score")) refresh();
      };

  void refresh() {
    main.removeCallbacks(warm);
    if (mode != 0) main.postDelayed(warm, 180);
  }

  void prepare() {
    if (mode == 0 || !power.isInteractive()) return;
    try {
      if (next >= 0
          && next != book.num("last", -1)
          && prepared != null
          && signature.equals(book.signature(next))
          && book.range("active").contains(next)) return;
      prepared = null;
      next = book.choose();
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

  void request() {
    if (mode == 0 || (mode != 1 && !due)) return;
    int ticket = ++generation;
    PowerManager.WakeLock lock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Glance:lock");
    lock.setReferenceCounted(false);
    lock.acquire(6500);
    long start = SystemClock.elapsedRealtime();
    worker.schedule(
        () -> {
          try {
            if (ticket != generation
                || prepared == null
                || SystemClock.elapsedRealtime() - start > 1300) return;
            synchronized (Book.class) {
              if (!signature.equals(book.signature(next)) || !book.range("active").contains(next))
                return;
              WallpaperManager manager = WallpaperManager.getInstance(this);
              Display d =
                  getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
              if (d == null) return;
              int state = d.getState();
              if (state != Display.STATE_OFF
                  && state != Display.STATE_DOZE
                  && state != Display.STATE_DOZE_SUSPEND) return;
              if (mode == 0
                  || mode != book.num("mode", 0)
                  || ticket != generation
                  || SystemClock.elapsedRealtime() - start > 1300
                  || power.isInteractive()) return;
              if (submit(manager, prepared) == 0) throw new IOException();
              prepared = null;
              due = false;
              book.put("last", next);
              book.set("error", "");
            }
          } catch (Exception e) {
            book.set("error", "系统更换失败，请检查壁纸权限或设备策略");
          } finally {
            if (lock.isHeld()) lock.release();
          }
        },
        350,
        TimeUnit.MILLISECONDS);
  }

  public IBinder onBind(Intent i) {
    return null;
  }

  public int onStartCommand(Intent intent, int flags, int start) {
    generation++;
    if (book == null) {
      book = new Book(this);
      power = getSystemService(PowerManager.class);
    }
    mode = book.num("mode", 0);
    if (mode == 0) {
      stopSelf();
      return START_NOT_STICKY;
    }
    startForeground(
        1,
        Reminder.note(this, "rotation", "锁屏轮换", mode == 1 ? "熄屏后更换 · 快速亮屏跳过" : "定时到期后仅在熄屏时更换", 2));
    if (!registered) {
      IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
      filter.addAction(Intent.ACTION_SCREEN_ON);
      if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED);
      else registerReceiver(receiver, filter);
      book.p.registerOnSharedPreferenceChangeListener(updates);
      registered = true;
      running = true;
    }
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
      book.p.unregisterOnSharedPreferenceChangeListener(updates);
    }
    if (timer != null) timer.cancel(false);
    worker.shutdown();
    super.onDestroy();
  }
}
