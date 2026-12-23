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

    @Override
    int submit(WallpaperManager m, byte[] data) {
      assertFalse(power.isInteractive());
      assertTrue(data.length > 5000);
      writes++;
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
      display(false);
      display(true);
      settle();
      assertEquals(0, service.writes);
      display(false);
      b.savePlacement(service.next, new Placement(30, 0));
      settle();
      assertEquals(0, service.writes);
      display(true);
      service.worker.submit(service::prepare).get();
      display(false);
      settle();
      assertEquals(1, service.writes);
      display(true);
      service.worker.submit(service::prepare).get();
      display(false);
      b.put("mode", 0);
      settle();
      assertEquals(1, service.writes);
      display(true);
      b.put("mode", 15);
      service.onStartCommand(new Intent(), 0, 2);
      service.worker.submit(() -> {}).get();
      display(false);
      settle();
      assertEquals(1, service.writes);
      service.due = true;
      service.request();
      settle();
      assertEquals(2, service.writes);
    } finally {
      ctrl.destroy();
    }
  }
}
