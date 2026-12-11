package it.labelbridge.android;

import android.content.Context;
import local.wlcs.*;
import java.io.*;
import java.net.Socket;
import java.nio.charset.Charset;
import java.util.*;
import java.util.concurrent.*;

final class PrinterQueue implements BridgeApi.Printing {
    interface Reporter { void event(String event); }
    private final Context context;
    private final Reporter reporter;
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<Runnable>(32));
    private long reserved;
    private volatile Task active;
    private volatile boolean enabled;
    private final java.util.concurrent.atomic.AtomicInteger generation = new java.util.concurrent.atomic.AtomicInteger();
    PrinterQueue(Context context, Reporter reporter) { this.context = context; this.reporter = reporter; }
    void enable(boolean value) { enabled = value; }
    int pending() { return worker.getQueue().size() + (active == null ? 0 : 1); }
    @Override public String commands(List<String> commands, int pause, boolean raw, BridgeConfig config) {
        List<String> prepared = new ArrayList<>(); long cost = 0;
        // Validate/prepare the entire job before enqueuing: an unsupported later label
        // must not fail after preceding labels in the same request have already printed.
        for (String command : commands) {
            String formatted = config.label.apply(command); prepared.add(formatted); cost += formatted.length() * 2L;
        }
        return submit(cost, (task) -> {
            for (int i = 0; i < prepared.size(); i++) {
                task.check();
                byte[] bytes = raw ? TcpTransport.lowBytes(prepared.get(i)) : prepared.get(i).getBytes(Charset.forName("windows-1252"));
                task.send(config, bytes);
                if (i < prepared.size() - 1 && pause > 0) Thread.sleep(pause);
            }
        });
    }
    private interface Work { void run(Task task) throws Exception; }
    private synchronized String submit(long cost, Work work) {
        if (!enabled) throw new IllegalStateException("Avvia il servizio di stampa nell'app");
        if (cost > 32L * 1024 * 1024 - reserved) throw new IllegalStateException("Coda occupata: attendi il completamento dei lavori");
        String id = java.util.UUID.randomUUID().toString().substring(0, 8);
        Task task = new Task(id, cost, work); reserved += cost;
        try { worker.execute(task); }
        catch (RejectedExecutionException e) { reserved -= cost; throw new IllegalStateException("Coda piena: attendi e riprova"); }
        reporter.event("In coda · " + id); return id;
    }
    void cancelAll() {
        generation.incrementAndGet();
        List<Runnable> pending = new ArrayList<>(); worker.getQueue().drainTo(pending);
        for (Runnable item : pending) { Task task = (Task) item; release(task.cost); reporter.event("Annullato · " + task.id); }
        Task current = active; if (current != null) current.cancel();
    }
    private synchronized void release(long cost) { reserved -= cost; }
    private final class Task implements Runnable {
        final String id; final long cost; final Work work;
        final int epoch;
        volatile boolean cancelled; volatile Socket socket; volatile Thread thread;
        Task(String id, long cost, Work work) { this.id = id; this.cost = cost; this.work = work; this.epoch = generation.get(); }
        void check() throws InterruptedException { if (cancelled || epoch != generation.get() || Thread.currentThread().isInterrupted()) throw new InterruptedException(); }
        void cancel() {
            cancelled = true; Thread t = thread; if (t != null) t.interrupt();
            Socket s = socket; if (s != null) try { s.close(); } catch (IOException ignored) { }
        }
        void send(BridgeConfig config, byte[] bytes) throws Exception {
            check();
            TcpTransport.send(config.host, config.port, bytes, 30000, value -> {
                socket = value; if (cancelled) try { value.close(); } catch (IOException ignored) { }
            });
            socket = null;
        }
        @Override public void run() {
            active = this; thread = Thread.currentThread();
            reporter.event("Invio in corso · " + id);
            try { check(); work.run(this); check(); reporter.event("Inviato alla Zebra · " + id); }
            catch (Exception e) { reporter.event((cancelled ? "Interrotto" : "Invio non riuscito (esito da verificare)") + " · " + id + " · " + e.getClass().getSimpleName()); }
            finally { socket = null; thread = null; active = null; Thread.interrupted(); release(cost); }
        }
    }
}
