package local.wlcs;

import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/** Portable extraction of WLCS's TCP printing operation; no desktop dependencies. */
public final class LanPrinter {
    private LanPrinter() {
    }

    /**
     * Run on a worker thread, never Android's main thread.
     * A successful return confirms transmission, not physical printing.
     * There is no retry: after an uncertain failure, retrying may duplicate labels.
     * The timeout applies to connection establishment, not the output write or DNS.
     */
    public static void send(NetworkPrintRequest request, int connectTimeoutMillis)
            throws IOException {
        if (request == null || request.PrinterName == null
                || request.PrinterName.trim().isEmpty() || request.Command == null) {
            throw new IllegalArgumentException("Printer host and command are required");
        }
        if (request.Port < 1 || request.Port > 65535 || connectTimeoutMillis <= 0) {
            throw new IllegalArgumentException("Invalid port or connection timeout");
        }

        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(request.PrinterName, request.Port),
                    connectTimeoutMillis);
            try (DataOutputStream output = new DataOutputStream(socket.getOutputStream())) {
                // Preserve original WLCS behavior: low eight bits of each Java char.
                output.writeBytes(request.Command);
                output.flush();
            }
        }
    }
}
