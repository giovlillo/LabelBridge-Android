package local.wlcs;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Bounded HTTP/1.1 listener. The caller supplies an HTTP or TLS loopback socket. */
public final class LocalHttpServer implements Closeable {
    private final ServerSocket listener;
    private final BridgeApi api;
    private final ExecutorService clients = new ThreadPoolExecutor(2, 6, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<Runnable>(24));
    private volatile boolean closed;
    public LocalHttpServer(ServerSocket listener, BridgeApi api) { this.listener = listener; this.api = api; }
    public void start() {
        Thread accept = new Thread(() -> {
            while (!closed) {
                try {
                    Socket socket = listener.accept();
                    if (!socket.getInetAddress().isLoopbackAddress()) { socket.close(); continue; }
                    try { clients.execute(() -> serve(socket)); }
                    catch (RejectedExecutionException e) { socket.close(); }
                } catch (IOException e) { if (!closed) closeQuietly(); }
            }
        }, "labelbridge-http");
        accept.setDaemon(true); accept.start();
    }
    private void serve(Socket socket) {
        try (Socket connection = socket) {
            connection.setSoTimeout(15000);
            InputStream input = new BufferedInputStream(connection.getInputStream());
            String first = line(input, 8192);
            if (first == null) return;
            String[] parts = first.split(" ");
            if (parts.length != 3 || !parts[2].startsWith("HTTP/1.")) return;
            Map<String, String> headers = new HashMap<>(); int headerSize = 0;
            while (true) {
                String value = line(input, 8192);
                if (value == null) return;
                if (value.isEmpty()) break;
                headerSize += value.length();
                if (headerSize > 32768) throw new IOException("Headers too large");
                int colon = value.indexOf(':');
                if (colon < 1) throw new IOException("Invalid header");
                String key = value.substring(0, colon).trim().toLowerCase(Locale.ROOT);
                if (headers.containsKey(key) && (key.equals("content-length") || key.equals("host") || key.equals("transfer-encoding")))
                    throw new IOException("Duplicate framing header");
                headers.put(key, value.substring(colon + 1).trim());
            }
            String origin = headers.get("origin");
            if (origin != null && !OriginPolicy.isGls(origin)) {
                write(connection, api.error(403, "Origine non autorizzata"), null); return;
            }
            String host = headers.get("host");
            if (host == null || !(host.matches("(?i)(localhost|127\\.0\\.0\\.1)(:[0-9]+)?") || host.matches("\\[::1\\](:[0-9]+)?"))) {
                write(connection, api.error(403, "Host locale non valido"), null); return;
            }
            if (parts[0].equals("OPTIONS")) {
                write(connection, new ApiResponse(204, "text/plain", ""), origin); return;
            }
            byte[] body;
            if (headers.containsKey("transfer-encoding")) {
                if (headers.containsKey("content-length") || !"chunked".equalsIgnoreCase(headers.get("transfer-encoding")))
                    throw new IOException("Invalid message framing");
                body = chunks(input);
            } else {
                int length;
                try { length = Integer.parseInt(headers.getOrDefault("content-length", "0")); }
                catch (NumberFormatException e) { throw new IOException("Invalid content length"); }
                if (length < 0 || length > BridgeApi.MAX_BODY) {
                    write(connection, api.error(413, "Richiesta troppo grande"), origin); return;
                }
                body = read(input, length);
            }
            write(connection, api.handle(parts[0], parts[1], new String(body, StandardCharsets.UTF_8)), origin);
        } catch (IOException | RuntimeException ignored) {
            // Malformed or interrupted requests close their connection, without storing request data.
        }
    }
    private static String line(InputStream input, int max) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(); int c;
        while ((c = input.read()) != -1) {
            if (c == '\n') {
                byte[] b = bytes.toByteArray(); int n = b.length;
                if (n > 0 && b[n - 1] == '\r') n--;
                return new String(b, 0, n, StandardCharsets.ISO_8859_1);
            }
            if (bytes.size() >= max) throw new IOException("Line too large");
            bytes.write(c);
        }
        return null;
    }
    private static byte[] read(InputStream input, int n) throws IOException {
        byte[] bytes = new byte[n]; int offset = 0;
        while (offset < n) { int count = input.read(bytes, offset, n - offset); if (count < 0) throw new EOFException(); offset += count; }
        return bytes;
    }
    private static byte[] chunks(InputStream input) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        while (true) {
            String size = line(input, 128); if (size == null) throw new EOFException();
            int length;
            try { length = Integer.parseInt(size.split(";", 2)[0].trim(), 16); }
            catch (NumberFormatException e) { throw new IOException("Invalid chunk"); }
            if (length < 0 || length > BridgeApi.MAX_BODY - bytes.size()) throw new IOException("Body too large");
            if (length == 0) {
                int trailerSize = 0; String trailer;
                while ((trailer = line(input, 8192)) != null && !trailer.isEmpty()) {
                    trailerSize += trailer.length(); if (trailerSize > 32768) throw new IOException("Trailer too large");
                }
                return bytes.toByteArray();
            }
            bytes.write(read(input, length));
            if (!"".equals(line(input, 2))) throw new IOException("Invalid chunk ending");
        }
    }
    private static void write(Socket socket, ApiResponse response, String origin) throws IOException {
        byte[] body = response.body.getBytes(StandardCharsets.UTF_8);
        String reason = response.status < 300 ? "OK" : "Error";
        StringBuilder h = new StringBuilder("HTTP/1.1 " + response.status + " " + reason + "\r\n");
        h.append("Content-Type: ").append(response.contentType).append("\r\nContent-Length: ").append(body.length);
        h.append("\r\nConnection: close\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\n");
        if (origin != null) {
            h.append("Access-Control-Allow-Origin: ").append(origin).append("\r\nVary: Origin\r\n");
            h.append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n");
            h.append("Access-Control-Allow-Headers: Content-Type, Authorization, X-Requested-With\r\n");
            h.append("Access-Control-Allow-Credentials: true\r\nAccess-Control-Allow-Private-Network: true\r\n");
        }
        OutputStream output = socket.getOutputStream();
        output.write(h.append("\r\n").toString().getBytes(StandardCharsets.US_ASCII)); output.write(body); output.flush();
    }
    private void closeQuietly() { try { close(); } catch (IOException ignored) { } }
    @Override public void close() throws IOException {
        closed = true; listener.close(); clients.shutdownNow();
    }
}
