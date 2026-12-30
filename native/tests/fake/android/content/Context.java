package android.content;

import android.content.pm.PackageManager;

public class Context {
    public static final String WIFI_SERVICE = "wifi", ACTIVITY_SERVICE = "activity";

    public Context getApplicationContext() {
        return this;
    }

    public Object getSystemService(String name) {
        return name.equals(WIFI_SERVICE) ? android.net.wifi.WifiManager.it : new android.app.ActivityManager();
    }

    public ContentResolver getContentResolver() {
        return new ContentResolver();
    }

    public PackageManager getPackageManager() {
        return new PackageManager();
    }

    public Intent registerReceiver(BroadcastReceiver r, IntentFilter f) {
        android.net.wifi.WifiManager.it.receiver = r;
        return null;
    }
}
