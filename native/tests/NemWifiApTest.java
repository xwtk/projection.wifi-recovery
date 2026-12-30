package com.daudio.app.phoneprojection.wireless.service;

import android.app.ActivityManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.ComponentName;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.ExtendedWindowManager;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/** Host only: NemWifiAp against fake Wi-Fi services, one per boot. Times are uptime in ms. */
public final class NemWifiApTest {
    static WifiManager wm;
    static int failed;

    static void check(String what, boolean ok) {
        System.out.println((ok ? "ok: " : "FAIL: ") + what + (ok ? "" : "  client=" + wm.client + " ap=" + wm.ap + " wifi_on="
                + Settings.Global.wifiOn + " asked=" + asked() + " " + wm.calls));
        if (!ok) failed++;
    }

    /** a restart: every static of NemWifiAp as in a new process */
    static void boot(int wifiOn, long armedAt) throws Exception {
        for (Field f : NemWifiAp.class.getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) || Modifier.isFinal(f.getModifiers())) continue;
            f.setAccessible(true);
            if (f.getType() == boolean.class) f.setBoolean(null, false);
            else f.set(null, null);
        }
        Handler.clear();
        ActivityManager.tasks.clear();
        wm = WifiManager.it = new WifiManager();
        Settings.Global.wifiOn = wifiOn;
        Log.said.clear();
        SystemClock.now = armedAt;
    }

    static void arm() {
        NemWifiAp.arm(new WirelessPhoneProjectionService());
    }

    /** how often it got to asking the phone; without a wlan0 with an address, as here, it says so instead */
    static int asked() {
        int n = 0;
        for (String s : Log.said) if (s.endsWith("asked to join the access point")) n++;
        return n;
    }

    static boolean projection() {
        return wm.client == 1 && wm.ap == 13 && wm.mode == 2 && Settings.Global.wifiOn == 0;
    }

    static void settings(boolean show) {
        ActivityManager.RunningTaskInfo t = new ActivityManager.RunningTaskInfo();
        t.topActivity = new ComponentName(show ? "com.hkmc.wifisettings" : "home", "x");
        ActivityManager.tasks.clear();
        ActivityManager.tasks.add(t);
        if (show) wm.ap(false, 0); // WifiClientSettings.onResume
        ExtendedWindowManager.listener.notifyWindowVisibility(new ComponentName("com.hkmc.wifisettings", "x"), show);
    }

    public static void main(String[] a) throws Exception {
        BluetoothAdapter.bonded.add(new BluetoothDevice("phone"));

        boot(1, 35000); // EV6: the access point up before this, wifi_on left at 1
        wm.ap = 13;
        wm.mode = 2;
        arm();
        Handler.until(60000);
        check("EV6, Wi-Fi on before the restart: hotspot untouched, Wi-Fi saved as off", projection() && wm.calls.toString().equals("[wifi false]"));
        settings(true);
        Handler.until(65000);
        check("then the Wi-Fi settings open: the hotspot stays off while they show", wm.ap == 11);
        settings(false);
        Handler.until(75000);
        check("and closed: the hotspot is back", projection());

        boot(1, 30000); // EV6: armed first, the access point after
        arm();
        wm.ap(true, 2);
        Handler.until(60000);
        check("EV6, the hotspot up after this: the same", projection() && wm.calls.toString().equals("[wifi false]"));

        boot(1, 30000); // Hyundai/Kia main image: client Wi-Fi instead
        arm();
        wm.setWifiEnabled(true);
        Handler.until(60000);
        check("Hyundai/Kia, Wi-Fi on before the restart: off, the hotspot on, the phone asked once", projection() && asked() == 1);

        boot(1, 35000); // the same, the firmware first
        wm.client = 3;
        arm();
        Handler.until(60000);
        check("Hyundai/Kia, Wi-Fi up before this: the same", projection() && asked() == 1);

        for (int at = 36001; at < 37500; at += 1000) { // wireless.projection starts the access point first: up, or starting
            boot(1, 35000);
            wm.client = 3;
            arm();
            Handler.until(at);
            wm.ap(true, 2);
            Handler.until(60000);
            check("Hyundai/Kia with wireless.projection: one hotspot, the phone asked once", wm.calls.size() == 1 && projection() && asked() == 1);
        }

        boot(0, 35000);
        wm.ap = 13;
        wm.mode = 2;
        arm();
        Handler.until(50000);
        check("Wi-Fi off before the restart: nothing is touched", projection() && wm.calls.isEmpty());
        wm.ap(false, 0);
        Handler.until(52000);
        wm.setWifiEnabled(true);
        Handler.until(80000);
        check("Wi-Fi turned on during the drive, soon after the start: stays on", wm.client == 3 && Settings.Global.wifiOn == 1);
        wm.setWifiEnabled(false);
        Handler.until(100000);
        check("and off again: the hotspot is back, the phone asked", projection() && asked() == 1);

        boot(1, 400000); // PhoneProjection started again during a drive on Wi-Fi
        wm.client = 3;
        arm();
        Handler.until(500000);
        check("started again during a drive: Wi-Fi in use stays on", wm.client == 3 && wm.calls.isEmpty());

        boot(1, 30000); // no Wi-Fi module: neither ever starts
        arm();
        Handler.until(200000);
        wm.setWifiEnabled(true);
        Handler.until(300000);
        check("Wi-Fi turned on long after the start: stays on", wm.client == 3);
        System.out.println(failed == 0 ? "NemWifiApTest: PASS" : "NemWifiApTest: FAIL");
        System.exit(failed == 0 ? 0 : 1);
    }
}
