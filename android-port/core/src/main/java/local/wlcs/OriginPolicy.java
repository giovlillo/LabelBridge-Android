package local.wlcs;

import java.net.URI;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public final class OriginPolicy {
    public static final String GLS = "https://weblabeling.gls-italy.com";
    private static final Set<String> PATHS = new HashSet<>(Arrays.asList(
        "/", "/getinfo", "/isrunning", "/getmachinename", "/getprinterslist",
        "/printglsvianetwork", "/printzplviadriver", "/printepl", "/printpdf",
        "/printglsviaserialport", "/printzplviaserialport", "/selectdirectory",
        "/getonefilefromdirectory", "/writefile", "/deletefile", "/writebarcodefile", "/writelog"));
    private OriginPolicy() { }
    public static boolean isGls(String value) {
        try {
            URI u = URI.create(value);
            return "https".equalsIgnoreCase(u.getScheme()) && "weblabeling.gls-italy.com".equalsIgnoreCase(u.getHost())
                && (u.getPort() == -1 || u.getPort() == 443) && u.getRawUserInfo() == null;
        } catch (Exception e) { return false; }
    }
    public static boolean isLocalApi(String value) {
        try {
            URI u = URI.create(value);
            String host = u.getHost();
            return ("http".equalsIgnoreCase(u.getScheme()) || "https".equalsIgnoreCase(u.getScheme()))
                && ("127.0.0.1".equals(host) || "localhost".equalsIgnoreCase(host) || "[::1]".equals(host) || "::1".equals(host))
                && u.getRawUserInfo() == null && PATHS.contains(normalizePath(u.getPath()));
        } catch (Exception e) { return false; }
    }
    public static String normalizePath(String value) {
        String path = value == null || value.isEmpty() ? "/" : value.split("\\?", 2)[0];
        while (path.length() > 1 && path.endsWith("/")) path = path.substring(0, path.length() - 1);
        return path.toLowerCase(java.util.Locale.ROOT);
    }
}
