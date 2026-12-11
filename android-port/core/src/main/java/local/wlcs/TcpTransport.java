package local.wlcs;

import java.io.IOException;
import java.net.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Cancellable byte transport with a finite lifetime for connect/write operations. */
public final class TcpTransport {
    private static final ScheduledExecutorService WATCHDOG = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "labelbridge-timeout"); thread.setDaemon(true); return thread;
    });
    private TcpTransport() { }
    public static void send(String host, int port, byte[] bytes, int timeoutMillis,
                            Consumer<Socket> onSocket) throws IOException {
        if (host == null || host.trim().isEmpty() || port < 1 || port > 65535 || bytes == null || timeoutMillis <= 0)
            throw new IllegalArgumentException("Destinazione o dati non validi");
        try (Socket socket = new Socket()) {
            ScheduledFuture<?> timeout = WATCHDOG.schedule(() -> {
                try { socket.close(); } catch (IOException ignored) { }
            }, timeoutMillis, TimeUnit.MILLISECONDS);
            try {
                if (onSocket != null) onSocket.accept(socket);
                socket.connect(new InetSocketAddress(host, port), Math.min(timeoutMillis, 5000));
                socket.getOutputStream().write(bytes); socket.getOutputStream().flush();
            } finally { timeout.cancel(false); }
        }
    }
    public static byte[] lowBytes(String value) {
        byte[] bytes = new byte[value.length()];
        for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) value.charAt(i);
        return bytes;
    }
}
