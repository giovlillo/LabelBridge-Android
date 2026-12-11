package it.labelbridge.android;

import android.app.Application;

public final class BridgeApplication extends Application {
    private AppRuntime runtime;
    @Override public void onCreate() { super.onCreate(); runtime = new AppRuntime(this); }
    public AppRuntime runtime() { return runtime; }
}
