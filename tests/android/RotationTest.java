package ink.glance.study;

import static org.junit.Assert.*;

import android.app.*;
import android.content.*;
import android.hardware.display.DisplayManager;
import android.os.*;
import android.view.Display;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "w360dp-h780dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RotationTest {
  public static class Probe extends Rotation {
    volatile int writes;
    final java.util.concurrent.Semaphore submitted = new java.util.concurrent.Semaphore(0);

    @Override
    int submit(WallpaperManager m, byte[] data) {
      assertFalse(power.isInteractive());
      assertTrue(data.length > 5000);
      writes++;
      submitted.release();
      return 1;
    }
  }

  Probe service;

  void display(boolean on) {
    Shadows.shadowOf(service.power).setIsInteractive(on);
    Shadows.shadowOf(service.getSystemService(DisplayManager.class).getDisplay(0))
        .setState(on ? Display.STATE_ON : Display.STATE_OFF);
    service.receiver.onReceive(
        service, new Intent(on ? Intent.ACTION_SCREEN_ON : Intent.ACTION_SCREEN_OFF));
  }

  void settle() throws Exception {
    service.worker.schedule(() -> {}, 480, TimeUnit.MILLISECONDS).get(4, TimeUnit.SECONDS);
  }

  @Test
  public void recommendedRotationDropsAnObsoletePreparedImage() throws Exception {
    var ctrl = Robolectric.buildService(Probe.class).create();
    try {
      service = ctrl.get();
      Book b = new Book(service);
      b.put("mode", 1);
      b.set("scope", "し");
      b.set("active", "あ");
      service.onStartCommand(new Intent(), 0, 1);
      service.worker.submit(() -> {}).get();
      assertEquals(0, service.next);
      b.put("smartWalls", WallPicks.SCOPE);
      service.worker.submit(service::prepare).get();
      assertEquals(11, service.next);
      b.set("scope", "い");
      service.worker.submit(service::prepare).get();
      assertEquals(1, service.next);
      b.put("smartWalls", WallPicks.OFF);
      service.worker.submit(service::prepare).get();
      assertEquals(0, service.next);
      assertEquals(0, service.writes);
    } finally {
      ctrl.destroy();
    }
  }

  @Test
  public void switchingCoursesDoesNotChangePinnedRotation() throws Exception {
    var ctrl = Robolectric.buildService(Probe.class).create();
    try {
      service = ctrl.get();
      Book b = new Book(service);
      b.put("mode", 1);
      b.set("active", "あ");
      service.onStartCommand(new Intent(), 0, 1);
      service.worker.submit(() -> {}).get();
      b.set("studying", Course.ENGLISH);
      Book words = new Book(service);
      words.set("active", words.id(3));
      service.worker.submit(service::prepare).get();
      assertFalse(service.book.vocab());
      assertEquals(0, service.next);
      b.set("wallCourse", Course.ENGLISH);
      service.worker.submit(service::prepare).get();
      assertTrue(service.book.vocab());
      assertEquals(3, service.next);
      assertNotNull(service.prepared);
      assertEquals(0, service.writes);
    } finally {
      ctrl.destroy();
    }
  }

  @Test
  public void quickLock() throws Exception {
    var ctrl = Robolectric.buildService(Probe.class).create();
    try {
      service = ctrl.get();
      new Book(service).put("mode", 1);
      service.onStartCommand(new Intent(), 0, 1);
      service.worker.submit(() -> {}).get();
      int first = service.next;
      Shadows.shadowOf(service.power).setIsInteractive(false);
      Shadows.shadowOf(service.getSystemService(DisplayManager.class).getDisplay(0))
          .setState(Display.STATE_OFF);
      service.displayListener.onDisplayChanged(0);
      assertTrue("short lock", service.submitted.tryAcquire(150, TimeUnit.MILLISECONDS));
      display(false);
      service.worker.submit(() -> {}).get();
      assertNotNull(service.prepared);
      assertNotEquals(first, service.next);
      assertEquals(1, service.writes);
      display(true);
      display(false);
      assertTrue("second short lock", service.submitted.tryAcquire(150, TimeUnit.MILLISECONDS));
    } finally {
      ctrl.destroy();
    }
  }

  @Test
  public void screenTransitions() throws Exception {
    var ctrl = Robolectric.buildService(Probe.class).create();
    try {
      service = ctrl.get();
      Book b = new Book(service);
      b.put("mode", 1);
      service.onStartCommand(new Intent(), 0, 1);
      service.worker.submit(() -> {}).get();
      assertNotNull(service.prepared);
      assertEquals(0, service.writes);
      // Broadcast arrives while the panel is still on. A wake cancels the pending write.
      service.receiver.onReceive(service, new Intent(Intent.ACTION_SCREEN_OFF));
      display(true);
      settle();
      assertEquals(0, service.writes);
      // Late display transition used to miss the only check, at 350 ms.
      Shadows.shadowOf(service.power).setIsInteractive(false);
      service.receiver.onReceive(service, new Intent(Intent.ACTION_SCREEN_OFF));
      Thread.sleep(420);
      assertEquals(0, service.writes);
      Shadows.shadowOf(service.getSystemService(DisplayManager.class).getDisplay(0))
          .setState(Display.STATE_DOZE);
      assertTrue(service.submitted.tryAcquire(1, TimeUnit.SECONDS));
      display(true);
      service.worker.submit(() -> {}).get();
      b.savePlacement(service.next, new Placement(30, 0));
      display(false);
      settle();
      assertEquals(2, service.writes);
      display(true);
      service.receiver.onReceive(service, new Intent(Intent.ACTION_SCREEN_OFF));
      b.put("mode", 0);
      settle();
      assertEquals(2, service.writes);
      b.put("mode", 15);
      service.onStartCommand(new Intent(), 0, 2);
      service.worker.submit(() -> {}).get();
      display(false);
      settle();
      assertEquals(2, service.writes);
      service.due = true;
      service.request();
      settle();
      assertEquals(3, service.writes);
    } finally {
      ctrl.destroy();
    }
  }
}
