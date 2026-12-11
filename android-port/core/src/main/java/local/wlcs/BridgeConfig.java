package local.wlcs;

/** Configuration is local; no MDM enrollment or Intune SDK is required. */
public final class BridgeConfig {
    /** Portal destination, not an IP printer discovered on the network. */
    public static final String A4_PRINTER = "Scegli stampante A4…";
    /** Accept a previously saved portal destination without displaying it again. */
    public static boolean isA4Destination(String name) {
        return name != null && (A4_PRINTER.equalsIgnoreCase(name.trim())
                || "UTAX A4 (stampa Android)".equalsIgnoreCase(name.trim()));
    }
    public final String host, alias;
    public final int port, httpPort, httpsPort;
    public final LabelFormat label;
    public BridgeConfig(String host, String alias, int port, int httpPort, int httpsPort) {
        this(host, alias, port, httpPort, httpsPort, LabelFormat.standard());
    }
    public BridgeConfig(String host, String alias, int port, int httpPort, int httpsPort, LabelFormat label) {
        if (host == null || host.trim().isEmpty() || host.contains("/") || host.contains(" "))
            throw new IllegalArgumentException("Inserisci l'indirizzo IP o il nome della Zebra");
        if (alias == null || alias.trim().isEmpty()) throw new IllegalArgumentException("Inserisci il nome stampante");
        if (isA4Destination(alias)) throw new IllegalArgumentException("Questo nome è riservato alle distinte A4; scegli un nome diverso per la Zebra");
        for (int p : new int[]{port, httpPort, httpsPort})
            if (p < 1 || p > 65535) throw new IllegalArgumentException("Porta non valida");
        if (httpPort == httpsPort) throw new IllegalArgumentException("Le porte HTTP e HTTPS devono essere diverse");
        this.host = host.trim(); this.alias = alias.trim(); this.port = port;
        this.httpPort = httpPort; this.httpsPort = httpsPort;
        if (label == null) throw new IllegalArgumentException("Formato etichetta mancante");
        this.label = label;
    }
}
