package it.labelbridge.android;

import android.os.Handler;
import android.os.Looper;
import java.time.Duration;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
@LooperMode(LooperMode.Mode.PAUSED)
public class NetworkPrintersTest {
    private static final class FakeBackend implements NetworkPrinters.Backend {
        final List<NetworkPrinters.Events> events = new ArrayList<>();
        int stops;
        public NetworkPrinters.Search start(String type, NetworkPrinters.Events listener) {
            events.add(listener); return () -> stops++;
        }
    }
    private void idle() { Shadows.shadowOf(Looper.getMainLooper()).idle(); }
    @Test public void mergesProtocolsAndLosesOnlyTheMatchingAdvertisement() {
        FakeBackend backend = new FakeBackend();
        NetworkPrinters printers = new NetworkPrinters(backend,new Handler(Looper.getMainLooper()),() -> "Zebra");
        printers.refresh(false); idle(); assertEquals(3,backend.events.size());
        backend.events.get(0).found("a","Office Laser 2"); backend.events.get(1).found("a","office laser 2");
        backend.events.get(2).found("b","Studio"); backend.events.get(0).found("z","Zebra");
        backend.events.get(0).found("bad","Fake\nname"); idle();
        assertEquals(2,printers.names().size()); assertEquals("Office Laser 2",printers.names().get(0));
        backend.events.get(0).lost("a"); idle(); assertEquals(2,printers.names().size());
        backend.events.get(1).lost("a"); idle(); assertEquals(Collections.singletonList("Studio"),printers.names());
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(8));
        assertEquals(3,backend.stops); assertTrue(printers.state().contains("Studio"));
        backend.events.get(2).lost("b"); idle(); assertEquals(Collections.singletonList("Studio"),printers.names());
    }
    @Test public void forceRefreshInvalidatesOldCallbacksAndNormalRefreshIsThrottled() {
        FakeBackend backend = new FakeBackend();
        NetworkPrinters printers = new NetworkPrinters(backend,new Handler(Looper.getMainLooper()),() -> "Zebra");
        printers.refresh(false); idle(); printers.refresh(false); idle(); assertEquals(3,backend.events.size());
        printers.refresh(true); idle(); assertEquals(6,backend.events.size()); assertEquals(3,backend.stops);
        backend.events.get(0).found("old","Old printer"); backend.events.get(3).found("new","New printer"); idle();
        assertEquals(Collections.singletonList("New printer"),printers.names());
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(8)); assertEquals(6,backend.stops);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(23));
        printers.refresh(false); idle(); assertEquals(9,backend.events.size()); assertTrue(printers.names().isEmpty());
    }
    @Test public void unavailableDiscoveryLeavesAnHonestAndroidChooserFallback() {
        NetworkPrinters printers = new NetworkPrinters((type,events) -> { throw new IllegalStateException("Unavailable"); },new Handler(Looper.getMainLooper()),() -> "Zebra");
        printers.refresh(true); idle();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(8));
        assertTrue(printers.names().isEmpty()); assertTrue(printers.state().contains("Android"));
    }
}
