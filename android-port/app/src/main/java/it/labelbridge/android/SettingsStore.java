package it.labelbridge.android;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.RestrictionsManager;
import android.os.Bundle;
import local.wlcs.BridgeConfig;
import local.wlcs.LabelFormat;

public final class SettingsStore {
    private final SharedPreferences preferences;
    private final Bundle defaults;
    public SettingsStore(Context context) {
        preferences = context.getSharedPreferences("printer", Context.MODE_PRIVATE);
        Bundle initial = null;
        try {
            RestrictionsManager manager = (RestrictionsManager) context.getSystemService(Context.RESTRICTIONS_SERVICE);
            if (manager != null) initial = manager.getApplicationRestrictions();
        } catch (RuntimeException ignored) { }
        defaults = initial == null ? new Bundle() : initial;
    }
    public String host() { return preferences.getString("host", defaults.getString("printer_host", "")); }
    public String alias() { return preferences.getString("alias", defaults.getString("printer_alias", "Zebra ZD421")); }
    public int number(String key, int fallback) { return preferences.getInt(key, defaults.getInt(key, fallback)); }
    public String labelWidth() { return preferences.getString("labelWidthMm", "100"); }
    public String labelHeight() { return preferences.getString("labelHeightMm", "150"); }
    public boolean applyLabelFormat() { return preferences.getBoolean("applyLabelFormat", true); }
    public boolean autoFitLabel() { return preferences.getBoolean("autoFitLabel", true); }
    public String labelMargin() { return preferences.getString("labelMarginMm", "2"); }
    public LabelFormat labelFormat() {
        return new LabelFormat(Double.parseDouble(labelWidth()), Double.parseDouble(labelHeight()),
                number("labelDpi", 203), applyLabelFormat(), autoFitLabel(), Double.parseDouble(labelMargin()));
    }
    public BridgeConfig get() {
        return new BridgeConfig(host(), alias(), number("port", 9100), number("httpPort", 1412), number("httpsPort", 1443), labelFormat());
    }
    public void save(BridgeConfig config) {
        preferences.edit().putString("host", config.host).putString("alias", config.alias).putInt("port", config.port)
                .putInt("httpPort", config.httpPort).putInt("httpsPort", config.httpsPort)
                .putString("labelWidthMm", Double.toString(config.label.widthMm))
                .putString("labelHeightMm", Double.toString(config.label.heightMm))
                .putInt("labelDpi", config.label.dpi).putBoolean("applyLabelFormat", config.label.enabled)
                .putBoolean("autoFitLabel", config.label.autoFit).putString("labelMarginMm", Double.toString(config.label.marginMm)).apply();
    }
    public String tlsPassword() {
        String password = preferences.getString("tlsPassword", null);
        if (password == null) { password = java.util.UUID.randomUUID().toString(); preferences.edit().putString("tlsPassword", password).commit(); }
        return password;
    }
}
