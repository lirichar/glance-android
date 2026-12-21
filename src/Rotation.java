package ink.glance.study;

import android.app.*;
import android.content.*;
import android.os.*;
import java.util.concurrent.*;

public class Rotation extends Service {
  final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
  Book book;
  boolean registered;
  ScheduledFuture<?> timer;
  BroadcastReceiver receiver =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          worker.execute(Rotation.this::rotate);
        }
      };

  void rotate() {
    try {
      Book.apply(book, book.choose());
    } catch (Exception e) {
      book.set("error", "系统更换失败，请检查壁纸权限或设备策略");
    }
  }

  public IBinder onBind(Intent i) {
    return null;
  }

  public int onStartCommand(Intent intent, int flags, int start) {
    book = new Book(this);
    int mode = book.num("mode", 0);
    if (mode == 0) {
      stopSelf();
      return START_NOT_STICKY;
    }
    startForeground(
        1, Reminder.note(this, "rotation", "锁屏轮换", mode == 1 ? "熄屏时准备下一张壁纸" : "定时更换中 · 点按进入一瞥", 2));
    if (registered) {
      unregisterReceiver(receiver);
      registered = false;
    }
    if (timer != null) timer.cancel(false);
    if (mode == 1) {
      IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
      if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED);
      else registerReceiver(receiver, filter);
      registered = true;
      worker.execute(this::rotate);
    } else timer = worker.scheduleWithFixedDelay(this::rotate, 0, mode, TimeUnit.MINUTES);
    return START_STICKY;
  }

  public void onDestroy() {
    if (registered) unregisterReceiver(receiver);
    worker.shutdownNow();
    super.onDestroy();
  }
}
