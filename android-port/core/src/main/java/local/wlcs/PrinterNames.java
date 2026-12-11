package local.wlcs;

import java.util.*;

/** Portal names from the configured label printer and real discovery results. */
public final class PrinterNames {
    private PrinterNames() { }
    public static String clean(String name) {
        if (name == null) return null;
        String value = name.trim();
        if (value.isEmpty() || value.length() > 160 || BridgeConfig.isA4Destination(value)) return null;
        for (int i=0; i<value.length(); i++) if (Character.isISOControl(value.charAt(i))) return null;
        return value;
    }
    public static List<String> list(String zebra, Collection<String> discovered) {
        List<String> result = new ArrayList<>(); result.add(zebra);
        if (discovered != null) for (String candidate : discovered) {
            String name = clean(candidate);
            if (name == null || result.stream().anyMatch(n -> n.equalsIgnoreCase(name))) continue;
            result.add(name); if (result.size() >= 64) break;
        }
        result.add(BridgeConfig.A4_PRINTER);
        return Collections.unmodifiableList(result);
    }
}
