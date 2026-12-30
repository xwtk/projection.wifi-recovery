package com.daudio.app.phoneprojection.wireless.service;

import android.app.ActivityManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.SystemClock;
import android.phoneprojection.WLDeviceInfo;
import android.provider.Settings;
import android.util.Log;
import android.view.ExtendedWindowManager;

import com.daudio.app.phoneprojection.c.b;
import com.daudio.app.phoneprojection.d;
import com.daudio.app.phoneprojection.wireless.a.f;
import com.daudio.app.phoneprojection.wireless.info.WPPDeviceStatusInfo;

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

    static WirelessPhoneProjectionService service;

    static void arm() {
        NemWifiAp.arm(service = new WirelessPhoneProjectionService());
    }

    /** how often it got to asking the phone; without a wlan0 with an address, as here, it says so instead */
    static int asked() {
        int n = 0;
        for (String s : Log.said) if (s.endsWith("asked to join the access point")) n++;
        return n;
    }

    /** hmg_nemesis#391: a boot with Wi-Fi off, with the phone on Bluetooth and wlan0 having an address */
    static void drive() throws Exception {
        boot(0, 30000);
        WirelessPhoneProjectionService.session = new WPPDeviceStatusInfo();
        WirelessPhoneProjectionService.connected = WirelessPhoneProjectionService.asked = 0;
        WirelessPhoneProjectionService.connecting = WirelessPhoneProjectionService.declines = WirelessPhoneProjectionService.adding = d.on = false;
        WirelessPhoneProjectionService.phone = null;
        f.known = new WLDeviceInfo();
        b.spp = true;
        arm();
        wm.receiver = NemWifiAp.self = new NemWifiAp() {
            @Override
            boolean hasAddress(String name) {
                return name.equals("wlan0") && SystemClock.now >= addressAt;
            }
        };
        addressAt = 0;
    }

    static long addressAt;

    static void ready(int ready) {
        service.ready(f.known, ready, null);
    }

    /** the phone asks at 30 s and the firmware's access point is up at 31: connected by 60 s, and how often */
    static int connects(int mode) {
        ready(1);
        wm.ap(true, mode);
        Handler.until(60000);
        return connects();
    }

    static void heard(int state) {
        NemWifiAp.self.onReceive(new Context(), new Intent("android.net.wifi.WIFI_AP_STATE_CHANGED", state));
    }

    static int connects() {
        return WirelessPhoneProjectionService.connected + WirelessPhoneProjectionService.asked;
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

        drive();
        check("#391, the phone asks before the firmware's hotspot is up: connected once", connects(2) == 1 && wm.calls.isEmpty());
        wm.ap(false, 0);
        Handler.until(65000);
        WirelessPhoneProjectionService.connecting = false;
        wm.ap(true, 2);
        Handler.until(90000);
        check("the hotspot goes off and on later: not connected again", connects() == 1);

        drive();
        addressAt = 34500;
        ready(1);
        wm.ap(true, 2);
        Handler.until(34900);
        check("wlan0 has no address yet: waits", connects() == 0);
        Handler.until(60000);
        check("and connects once it has", connects() == 1);

        drive();
        addressAt = Long.MAX_VALUE;
        check("wlan0 never gets one: left alone", connects(2) == 0);
        wm.ap(false, 0);
        Handler.until(65000);
        addressAt = 0;
        wm.ap(true, 2);
        Handler.until(90000);
        check("nor at a later hotspot", connects() == 0);

        drive();
        wm.ap(true, 2);
        Handler.until(32000);
        ready(1);
        Handler.until(60000);
        check("the hotspot is up first: the car's own connect, once", connects() == 1);

        drive();
        service.ready(f.known, 1, new Runnable() {
            public void run() {
                wm.ap(true, 2);
                Handler.until(31500); // up, and heard, while the service handles the request
            }
        });
        Handler.until(60000);
        check("the hotspot comes up while the service handles the request: connected once", connects() == 1);

        drive();
        ready(1);
        wm.ap(true, 2);
        Handler.until(32000);
        ready(1);
        Handler.until(60000);
        check("the phone asks again with the hotspot up: the car's own connect, once", connects() == 1);

        drive();
        wm.ap(true, 2);
        Handler.until(32000);
        WirelessPhoneProjectionService.declines = true;
        ready(1);
        Handler.until(60000);
        check("the car turns the phone down with the hotspot up: not tried again", connects() == 1);

        drive();
        ready(1);
        wm.ap(true, 2);
        Handler.until(32000);
        ready(1);
        WirelessPhoneProjectionService.connecting = false;
        Handler.until(60000);
        check("and that one is over at once: not connected again", connects() == 1);

        drive();
        WirelessPhoneProjectionService.adding = true;
        ready(1);
        wm.ap(true, 2);
        Handler.until(32000);
        ready(1);
        Handler.until(60000);
        check("the phone asks again and the car ignores that: still connected once", connects() == 1);

        drive();
        ready(1);
        wm.ap(true, 2);
        Handler.until(32000);
        WirelessPhoneProjectionService.phone = null;
        Handler.until(60000);
        check("another driver's profile meanwhile: left alone", connects() == 0);

        drive();
        ready(0);
        wm.ap(true, 2);
        Handler.until(60000);
        check("a phone that says it is not ready: left alone", connects() == 0);

        drive();
        ready(1);
        wm.ap(true, 2);
        Handler.until(32000);
        ready(0);
        Handler.until(60000);
        check("the phone is no longer ready: left alone", connects() == 0);

        drive();
        ready(1);
        wm.ap(true, 2);
        Handler.until(32000);
        d.meanwhile = new Runnable() {
            public void run() {
                ready(0);
            }
        };
        Handler.until(60000);
        check("the phone is no longer ready, said just before it is connected: left alone", connects() == 0);

        drive();
        ready(1);
        wm.ap(true, 2);
        Handler.until(32000);
        b.spp = false;
        Handler.until(60000);
        check("the phone's Bluetooth channel is gone: left alone", connects() == 0);

        for (int st = 1; st < 5; st++) { // from before the phone asks, and from after: 2 connecting, 3 connected
            drive();
            WirelessPhoneProjectionService.session.device = st == 1 || st == 4 ? 0 : st;
            d.on = st == 1;
            WirelessPhoneProjectionService.connecting = st == 4;
            ready(1);
            wm.ap(true, 2);
            Handler.until(32000);
            WirelessPhoneProjectionService.session.device = 0;
            WirelessPhoneProjectionService.connecting = d.on = false;
            Handler.until(60000);
            check("CarPlay (" + st + ") when the phone asks, over before the hotspot's 2 s are: left alone", connects() == 0);

            drive();
            ready(1);
            wm.ap(true, 2);
            Handler.until(32000);
            WirelessPhoneProjectionService.session.device = st == 1 || st == 4 ? 0 : st;
            d.on = st == 1;
            WirelessPhoneProjectionService.connecting = st == 4;
            Handler.until(60000);
            check("CarPlay (" + st + ") by the time the phone would be connected: left alone", connects() == 0);
        }

        drive();
        f.known.type = 1;
        check("an iPhone: left alone", connects(2) == 0);
        drive();
        f.known.transfer = 0;
        check("a phone on the cable: left alone", connects(2) == 0);
        drive();
        f.known.accepted = false;
        check("a phone whose first connection the owner has not accepted: left alone", connects(2) == 0);
        drive();
        check("the owner's hotspot: left alone", connects(1) == 0);

        drive();
        ready(1);
        wm.ap(true, 2);
        Handler.until(32000);
        wm.ap(false, 0);
        Handler.until(40000);
        check("the hotspot goes off again at once: not yet", connects() == 0);
        wm.ap(true, 2);
        Handler.until(60000);
        check("and connected when it is back", connects() == 1);

        drive(); // client Wi-Fi in use, the phone asks, Wi-Fi off, and another access point is quicker than this one
        wm.setWifiEnabled(true);
        Handler.until(35000);
        ready(1);
        wm.setWifiEnabled(false);
        Handler.until(36100);
        wm.ap(true, 2);
        Handler.until(37200);
        wm.ap(false, 0);
        Handler.until(38300);
        check("a restore under way is still done", wm.calls.contains("ap true"));

        drive(); // the same, and the news of this one's hotspot waits behind the retry due for the other
        wm.setWifiEnabled(true);
        Handler.until(35000);
        ready(1);
        wm.setWifiEnabled(false);
        Handler.until(36100);
        wm.mode = 2;
        heard(wm.ap = 13);
        Handler.until(36500);
        heard(wm.ap = 11);
        Handler.until(37600);
        wm.receiver = null;
        wm.ap = 13;
        Handler.until(38200);
        heard(13);
        Handler.until(60000);
        check("another hotspot, gone again, then this one's: asked once", wm.calls.contains("ap true") && connects() == 1);

        drive();
        wm.setWifiEnabled(true);
        Handler.until(35000);
        ready(1);
        wm.setWifiEnabled(false);
        Handler.until(60000);
        check("a hotspot this starts, with a phone that asked: asked once, as before", projection()
                && WirelessPhoneProjectionService.asked == 1 && WirelessPhoneProjectionService.connected == 0);
        wm.ap(false, 0);
        Handler.until(65000);
        WirelessPhoneProjectionService.connecting = false;
        wm.ap(true, 2);
        Handler.until(90000);
        check("and not at a later hotspot", connects() == 1);

        drive();
        addressAt = 40550;
        wm.setWifiEnabled(true);
        Handler.until(35000);
        wm.setWifiEnabled(false);
        Handler.until(38000); // on its way
        service.ready(f.known, 1, new Runnable() {
            public void run() {
                Handler.until(38600); // up, and heard, while the service handles the request
            }
        });
        Handler.until(60000);
        check("that hotspot comes up while the service handles the request, its address late: asked once", connects() == 1);
        wm.ap(false, 0);
        Handler.until(65000);
        WirelessPhoneProjectionService.connecting = false;
        wm.ap(true, 2);
        Handler.until(90000);
        check("and not at a later hotspot either", connects() == 1);
        wm.ap(false, 0);
        Handler.until(95000);
        ready(1);
        wm.ap(true, 2);
        Handler.until(120000);
        check("it goes off, the phone asks, and one this did not start comes up: connected", connects() == 2);
        b.spp = false;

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
