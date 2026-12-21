package ink.glance.study;

import android.app.*;
import android.content.*;
import java.util.*;

public class Reminder extends BroadcastReceiver {
  static Notification note(Context c, String id, String title, String msg, int priority) {
    NotificationManager n = c.getSystemService(NotificationManager.class);
    n.createNotificationChannel(new NotificationChannel(id, title, priority));
    return new Notification.Builder(c, id)
        .setSmallIcon(c.getApplicationInfo().icon)
        .setContentTitle(title)
        .setContentText(msg)
        .setContentIntent(
            PendingIntent.getActivity(
                c, 0, new Intent(c, Main.class), PendingIntent.FLAG_IMMUTABLE))
        .build();
  }

  static void schedule(Context c) {
    Book b = new Book(c);
    AlarmManager a = c.getSystemService(AlarmManager.class);
    PendingIntent p =
        PendingIntent.getBroadcast(
            c, 1, new Intent(c, Reminder.class), PendingIntent.FLAG_IMMUTABLE);
    a.cancel(p);
    int min = b.num("alarm", -1);
    if (min < 0) return;
    Calendar t = Calendar.getInstance();
    t.set(Calendar.HOUR_OF_DAY, min / 60);
    t.set(Calendar.MINUTE, min % 60);
    t.set(Calendar.SECOND, 0);
    if (t.getTimeInMillis() <= System.currentTimeMillis()) t.add(Calendar.DAY_OF_YEAR, 1);
    a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), p);
  }

  public void onReceive(Context c, Intent intent) {
    Book b = new Book(c);
    schedule(c);
    if (b.num("alarm", -1) >= 0 && !b.day().equals(b.get("done", "")))
      c.getSystemService(NotificationManager.class)
          .notify(2, note(c, "daily", "一瞥 · 今日练习", "有空听几个词吗？今天的练习还没完成。", 3));
  }
}
