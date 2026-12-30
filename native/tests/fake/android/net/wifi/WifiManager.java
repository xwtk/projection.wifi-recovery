package android.net.wifi;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.List;

/** WifiService and WifiController as every build has them: wifi_on is saved first; client Wi-Fi and an access point each drop a
 *  request for the other while they are on. Changes take a second each and are broadcast. */
public class WifiManager {
    public static final String WIFI_STATE_CHANGED_ACTION = "android.net.wifi.WIFI_STATE_CHANGED", EXTRA_WIFI_STATE = "wifi_state";
    public static WifiManager it;
    public BroadcastReceiver receiver;
    public final List<String> calls = new ArrayList<String>();
    public int client = 1, ap = 11, mode;

    public int getWifiState() {
        return client;
    }

    public int getWifiApState() {
        return ap;
    }

    public int getWifiApMode() {
        return mode;
    }

    public boolean isWifiApEnabled() {
        return ap == 13;
    }

    public WifiConfiguration getWifiApConfiguration() {
        return new WifiConfiguration();
    }

    public boolean setWifiEnabled(boolean on) {
        calls.add("wifi " + on);
        Settings.Global.wifiOn = on ? 1 : 0;
        if (ap == 12 || ap == 13 || on == (client == 2 || client == 3)) return true;
        client(on ? 2 : 0);
        client(on ? 3 : 1, 1000);
        return true;
    }

    public boolean setWifiApEnabledForConnectivity(WifiConfiguration c, boolean on) {
        calls.add("ap " + on);
        ap(on, 2);
        return true;
    }

    /** what the firmware, its settings screen or the owner's hotspot does */
    public void ap(boolean on, int m) {
        if (client == 2 || client == 3 || on == (ap == 12 || ap == 13)) return;
        mode = m;
        ap(on ? 12 : 10);
        final int then = on ? 13 : 11;
        new Handler(null, null).postDelayed(new Runnable() {
            public void run() {
                ap(then);
            }
        }, 1000);
    }

    void client(final int to, long ms) {
        new Handler(null, null).postDelayed(new Runnable() {
            public void run() {
                client(to);
            }
        }, ms);
    }

    void client(int to) {
        client = to;
        tell(WIFI_STATE_CHANGED_ACTION, to);
    }

    void ap(int to) {
        ap = to;
        tell("android.net.wifi.WIFI_AP_STATE_CHANGED", to);
    }

    void tell(final String action, final int state) {
        new Handler(null, null).postDelayed(new Runnable() {
            public void run() {
                if (receiver != null) receiver.onReceive(new Context(), new Intent(action, state));
            }
        }, 0);
    }
}
