package local.wlcs;

import org.junit.Test;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import static org.junit.Assert.*;

public class TcpTransportTest {
    @Test public void cancellationClosesSocketBeforeSending() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            try {
                TcpTransport.send("127.0.0.1", listener.getLocalPort(), new byte[]{1}, 1000, socket -> {
                    try { socket.close(); } catch (IOException ignored) { }
                });
                fail("Closed connection was used");
            } catch (IOException expected) { }
        }
    }
    @Test public void blockedWriteHasFiniteDeadline() throws Exception {
        CountDownLatch release = new CountDownLatch(1); ExecutorService peer = Executors.newSingleThreadExecutor();
        try (ServerSocket listener = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            Future<?> waiting = peer.submit(() -> {
                try (Socket socket = listener.accept()) { socket.setReceiveBufferSize(1024); release.await(10, TimeUnit.SECONDS); }
                catch (Exception e) { throw new RuntimeException(e); }
            });
            try {
                TcpTransport.send("127.0.0.1", listener.getLocalPort(), new byte[8 * 1024 * 1024], 500, null);
                fail("Blocked write unexpectedly completed");
            } catch (IOException expected) { }
            finally { release.countDown(); }
            waiting.get(15, TimeUnit.SECONDS);
        } finally { release.countDown(); peer.shutdownNow(); }
    }
}
