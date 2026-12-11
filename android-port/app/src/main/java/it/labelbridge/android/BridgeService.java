package it.labelbridge.android;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;

public final class BridgeService extends Service {
    static final String STOP = "it.labelbridge.android.STOP";
    private AppRuntime runtime;
    @Override public void onCreate() {
        super.onCreate(); runtime = ((BridgeApplication) getApplication()).runtime();
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        manager.createNotificationChannel(new NotificationChannel("printing", "Collegamento Zebra", NotificationManager.IMPORTANCE_LOW));
    }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && STOP.equals(intent.getAction())) {
            runtime.background.execute(runtime::stop); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); return START_NOT_STICKY;
        }
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this, BridgeService.class).setAction(STOP), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(this, "printing").setSmallIcon(R.drawable.ic_label)
                .setContentTitle("LabelBridge attivo").setContentText("Pronto a ricevere le etichette per la Zebra")
                .setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null, "Arresta", stop).build()).build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(100, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        else startForeground(100, notification);
        runtime.background.execute(runtime::start);
        return START_STICKY;
    }
    @Override public void onDestroy() { runtime.background.execute(runtime::stop); super.onDestroy(); }
    @Override public IBinder onBind(Intent intent) { return null; }
}
