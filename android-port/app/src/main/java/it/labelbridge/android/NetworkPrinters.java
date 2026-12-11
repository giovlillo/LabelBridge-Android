package it.labelbridge.android;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.*;
import java.util.function.Supplier;
import local.wlcs.PrinterNames;

/** Bounded DNS-SD discovery. Advertised names are not invented printer models or
 * a claim that a device is online/A4-capable. Printing still uses Android's chooser.
 */
final class NetworkPrinters {
    interface Events { void found(String key, String name); void lost(String key); void failed(); }
    interface Search { void stop(); }
    interface Backend { Search start(String type, Events events); }
    private final Backend backend;
    private final Handler main;
    private final Supplier<String> zebraName;
    private final List<Search> searches = new ArrayList<>();
    private final Map<String,String> found = new TreeMap<>();
    private volatile List<String> names = Collections.emptyList();
    private volatile String state = "Apri il selettore Android per scegliere tra tutte le stampanti disponibili.";
    private long lastStart = -30000;
    private int generation;
    NetworkPrinters(Context context, Supplier<String> zebraName) {
        this(new AndroidBackend((NsdManager)context.getSystemService(Context.NSD_SERVICE)), new Handler(Looper.getMainLooper()), zebraName);
    }
    NetworkPrinters(Backend backend, Handler main, Supplier<String> zebraName) {
        this.backend=backend; this.main=main; this.zebraName=zebraName;
    }
    List<String> names() { return names; }
    String state() { return state; }
    void refresh(boolean force) { main.post(() -> begin(force)); }
    private void begin(boolean force) {
        if (!force && SystemClock.elapsedRealtime() - lastStart < 30000) return;
        cancel(); lastStart=SystemClock.elapsedRealtime(); final int epoch=++generation;
        found.clear(); publish(); state="Ricerca stampanti di rete in corso…";
        for (String type : new String[]{"_ipp._tcp.","_ipps._tcp.","_printer._tcp."}) {
            try {
                Search search=backend.start(type, new Events() {
                    public void found(String key,String name) { main.post(() -> {
                        if (generation!=epoch) return;
                        String clean=PrinterNames.clean(name);
                        if (clean!=null && !clean.equalsIgnoreCase(zebraName.get()) && found.size()<64) {
                            found.put(type+key,clean); publish();
                        }
                    }); }
                    public void lost(String key) { main.post(() -> { if (generation==epoch) { found.remove(type+key); publish(); } }); }
                    public void failed() { /* Other services or Android's chooser can still be used. */ }
                });
                if (search!=null) searches.add(search);
            } catch (RuntimeException ignored) { }
        }
        main.postDelayed(() -> { if (generation==epoch) {
            cancel(); state=names.isEmpty() ? "Nessuna stampante annunciata trovata. Usa Scegli stampante A4 per l'elenco Android."
                    : "Stampanti di rete rilevate:\n" + String.join("\n",names);
        } },8000);
    }
    private void publish() {
        List<String> unique=new ArrayList<>();
        for (String name:found.values()) if (unique.stream().noneMatch(n -> n.equalsIgnoreCase(name))) unique.add(name);
        unique.sort(String.CASE_INSENSITIVE_ORDER); names=Collections.unmodifiableList(unique);
    }
    private void cancel() {
        generation++;
        for (Search search:searches) try { search.stop(); } catch (RuntimeException ignored) { }
        searches.clear();
    }
    private static final class AndroidBackend implements Backend {
        private final NsdManager manager;
        AndroidBackend(NsdManager manager) { this.manager=manager; }
        @Override public Search start(String type,Events events) {
            if (manager==null) return null;
            NsdManager.DiscoveryListener listener=new NsdManager.DiscoveryListener() {
                public void onDiscoveryStarted(String t) { }
                public void onDiscoveryStopped(String t) { }
                public void onStartDiscoveryFailed(String t,int error) { events.failed(); }
                public void onStopDiscoveryFailed(String t,int error) { events.failed(); }
                public void onServiceFound(NsdServiceInfo info) { events.found(info.getServiceName(),info.getServiceName()); }
                public void onServiceLost(NsdServiceInfo info) { events.lost(info.getServiceName()); }
            };
            manager.discoverServices(type,NsdManager.PROTOCOL_DNS_SD,listener);
            return () -> manager.stopServiceDiscovery(listener);
        }
    }
}
