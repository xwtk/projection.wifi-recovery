package com.daudio.app.phoneprojection.wireless.service;

import android.app.ActivityManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.ExtendedWindowManager;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * projection.wifi-recovery: wlan0 follows the Wi-Fi switch. Off, the default: the access point wireless CarPlay and
 * Android Auto use, with the phone on Bluetooth asked to join it. On: client Wi-Fi, after a restart too.
 * Shipped as smali in files/porter/delta (contributed on feature/epp-ewf, compiled against the unit's framework, which
 * has the OEM WifiManager and ExtendedWindowManager calls the SDK lacks).
 *
 * wlan0 is either the projection access point (apMode 2, setWifiApEnabledForConnectivity; the owner's hotspot is
 * another) or a Wi-Fi client. On a unit with wireless CarPlay or Android Auto, the firmware:
 * - starts the projection access point at every boot (WifiService's WifiInitThread) and never turns client Wi-Fi back
 *   on (checkAndStartWifi only reads wifi_on), whatever the switch was;
 * - drops a request for the access point while client Wi-Fi is on, and a client toggle while the access point is up;
 * - starts nothing when client Wi-Fi goes off, until the next boot;
 * - turns the access point off (setWifiApEnabled) each time its Wi-Fi settings screen comes to the front
 *   (WifiClientSettings.onResume), as on this unit wlan0 may be either (WifiManager.getEnableWIFIAPMode).
 *
 * So this, on the units WifiService starts the access point on (the same system features):
 * - at boot, when Wi-Fi was on before it (wifi_on, which WifiService saves before it acts), turns the access point the
 *   firmware started off and client Wi-Fi on, as a phone does;
 * - each time client Wi-Fi goes from on to off, starts the access point DELAY_MS later, unless the owner wants client
 *   Wi-Fi again by then or an access point is up or starting: the owner's hotspot and the stock "Hotspot, continue"
 *   turn client Wi-Fi off for an access point of their own;
 * - when the Wi-Fi settings screen turned it off with Wi-Fi off, starts it again once that screen no longer shows
 *   (the firmware's window visibility, ExtendedWindowManager). Not before: the screen turns it off again each time it
 *   resumes, which the projection's own "disconnected" popup makes it do within seconds.
 *
 * A phone that connected over Bluetooth while there was no access point waits for the car ("Continue on the vehicle
 * screen"): the car answered its projection request (requestWLDeviceReadyStatusUpdate) with nothing, and the service's
 * own call for an access point that comes up later (onWiFiConnectivityAP) clears the phone it would connect before it
 * reads it. So once an access point this started is up and wlan0 has its address, the phone is connected the way its
 * entry in the stock device list does (connectivityConnectPPHandler): the phone whose projection Bluetooth channel is
 * up, else one connected over Bluetooth, unless a projection is on already. Armed once from
 * WirelessPhoneProjectionService (onBind, onStartCommand).
 */
public final class NemWifiAp extends BroadcastReceiver implements Runnable, Handler.Callback {
    static final String TAG = "NemWifiAp";
    static final String AP_ACTION = "android.net.wifi.WIFI_AP_STATE_CHANGED";
    static final int AP_DISABLING = 10, AP_DISABLED = 11, AP_ENABLING = 12, AP_ENABLED = 13, AP_FAILED = 14;
    static final int CLIENT_DISABLING = 0, CLIENT_DISABLED = 1, CLIENT_ENABLING = 2, CLIENT_ENABLED = 3;
    /** apMode of the projection access point (WifiService.setWifiApEnabledForConnectivity) */
    static final int AP_MODE_CONNECTIVITY = 2;
    /** WifiService starts the projection access point on a unit with either (its mWirelessSupported) */
    static final String[] WIRELESS = {"com.hkmc.software.connectivity.carplay_wireless",
            "com.hkmc.software.connectivity.androidauto_wireless"};
    /** an access point that turned client Wi-Fi off for itself is starting by then */
    static final long DELAY_MS = 1500;
    /** from the projection access point up to asking the phone: Tethering has given wlan0 its address by then */
    static final long HANDOFF_MS = 2000;
    /** looks for wlan0's address, HANDOFF_MS apart, before the phone is left alone */
    static final int HANDOFF_TRIES = 3;
    /** uptime within which PhoneProjection starts with the boot: client Wi-Fi comes back if it was on before */
    static final long BOOT_MS = 180000;
    /** without the firmware's window visibility: how often to look whether the Wi-Fi settings are still in front */
    static final long POLL_MS = 2000;
    /** run(): start the access point, a phone joining it once up (RESTORE); ask the phone (HANDOFF); start it once the
     *  Wi-Fi settings are no longer in front (SETTINGS) */
    static final int RESTORE = 0, HANDOFF = 1, SETTINGS = 2;
    /** handleMessage(): one of the Wi-Fi settings' windows shows (arg1 1) or no longer does (0); obj, its class */
    static final int WINDOW = 1;
    /** the stock Wi-Fi settings, whose screen turns the access point off each time it comes to the front */
    static final String WIFI_SETTINGS = "com.hkmc.wifisettings";
    /** Settings.Global.WIFI_ON: 1 on, 2 on in airplane mode, 0 or 3 off */
    static final String WIFI_ON = "wifi_on";
    /** the interface the projection access point is on, whose address the car hands the phone */
    static final String WLAN = "wlan0";

    private static boolean armed;
    /** the access point up now (or last) was the projection one */
    private static boolean projectionUp;
    /** client Wi-Fi is on, or going on or off: its next off brings the projection access point back */
    private static boolean clientOn;
    /** the WirelessPhoneProjectionService that armed this */
    private static Context service;
    /** the projection access point this started: once it is up, a phone is asked to join */
    private static boolean handoff;
    /** the receiver, to which the window listener hands what it hears */
    static NemWifiAp self;
    /** the application context, for run() after a window change */
    private static Context app;
    /** Wi-Fi was on before this boot: client Wi-Fi takes the place of the access point the firmware starts */
    private static boolean bootClient;
    /** the access point is going off for client Wi-Fi (bootClient): client Wi-Fi goes on once it is off */
    private static boolean clientNext;
    /** the Wi-Fi settings turned the access point off with Wi-Fi off: it comes back once they no longer show */
    private static boolean waitSettings;
    /** the firmware took the window listener: it says when the Wi-Fi settings show */
    private static boolean windows;
    /** the Wi-Fi settings' windows that show (main thread only) */
    private static final Set<String> shown = new HashSet<String>();

    final Handler handler = new Handler(Looper.getMainLooper(), this);
    /** the context of the last change, for run() */
    private Context ctx;
    /** what run() does: RESTORE, HANDOFF or SETTINGS */
    private int next;
    /** HANDOFF: looks for wlan0's address left */
    private int tries;

    public static void arm(Context c) {
        synchronized (NemWifiAp.class) {
            if (armed || c == null) return;
            armed = true;
        }
        if (c.getClass().getName().endsWith(".WirelessPhoneProjectionService")) service = c;
        try {
            app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
            WifiManager wm = (WifiManager) app.getSystemService(Context.WIFI_SERVICE);
            projectionUp = wm.isWifiApEnabled() && wm.getWifiApMode() == AP_MODE_CONNECTIVITY;
            int st = wm.getWifiState();
            clientOn = st == CLIENT_DISABLING || st == CLIENT_ENABLING || st == CLIENT_ENABLED;
            self = new NemWifiAp();
            IntentFilter f = new IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION);
            f.addAction(AP_ACTION);
            app.registerReceiver(self, f);
            try {
                new ExtendedWindowManager(app).registerWindowVisibilityListener(new Windows());
                windows = true;
            } catch (Throwable t) {
                Log.e(TAG, "no window visibility: " + t);
            }
            bootClient = SystemClock.elapsedRealtime() < BOOT_MS && wifiWanted(app);
            Log.i(TAG, "armed (projection access point " + (projectionUp ? "up" : "down") + ", client Wi-Fi "
                    + (clientOn ? "on" : "off") + (bootClient ? ", on before the restart" : "") + ")");
            if (bootClient) toClient(app);
        } catch (Throwable t) {
            Log.e(TAG, "not armed: " + t);
        }
    }

    @Override
    public void onReceive(Context c, Intent i) {
        if (isInitialStickyBroadcast()) return; // the state at registration, not a change
        int st = i.getIntExtra(WifiManager.EXTRA_WIFI_STATE, -1);
        int then;
        try {
            if (AP_ACTION.equals(i.getAction())) {
                if (st == AP_ENABLED) {
                    WifiManager wm = (WifiManager) c.getSystemService(Context.WIFI_SERVICE);
                    projectionUp = wm.getWifiApMode() == AP_MODE_CONNECTIVITY;
                    waitSettings = false;
                    Log.i(TAG, "access point up (" + (projectionUp ? "projection" : "hotspot") + ")");
                    if (projectionUp && bootClient && SystemClock.elapsedRealtime() < BOOT_MS && wifiWanted(c)) {
                        toClient(c); // the firmware's boot access point, up after this was armed
                        return;
                    }
                    if (!handoff) return;
                    handoff = false;
                    if (!projectionUp) return;
                    then = HANDOFF;
                } else {
                    if (st == AP_ENABLING) return;
                    handoff = false; // down, or failed to start
                    if (next == HANDOFF) handler.removeCallbacks(this); // no phone to ask on it any more
                    if (clientNext && (st == AP_DISABLED || st == AP_FAILED)) {
                        clientNext = false;
                        WifiManager wm = (WifiManager) c.getSystemService(Context.WIFI_SERVICE);
                        Log.i(TAG, "Wi-Fi was on before the restart: client Wi-Fi on: " + wm.setWifiEnabled(true));
                    }
                    if ((st != AP_DISABLING && st != AP_DISABLED) || !projectionUp) return;
                    projectionUp = false;
                    Log.i(TAG, "projection access point down");
                    if (clientOn || clientNext || wifiWanted(c) || !settingsShown(c)) return;
                    waitSettings = true;
                    Log.i(TAG, "the Wi-Fi settings turned it off with Wi-Fi off: it comes back once they close");
                    if (windows) return; // handleMessage() hears it
                    then = SETTINGS;
                }
            } else {
                if (st == CLIENT_DISABLING || st == CLIENT_ENABLING || st == CLIENT_ENABLED) {
                    clientOn = true;
                    waitSettings = false; // client Wi-Fi it is
                    return;
                }
                if (st != CLIENT_DISABLED || !clientOn) return;
                clientOn = false;
                then = RESTORE;
            }
        } catch (Throwable t) {
            Log.e(TAG, "state: " + t);
            return;
        }
        later(c, then);
    }

    /** one of the Wi-Fi settings' windows showed or hid: once none shows, the access point they turned off comes back */
    @Override
    public boolean handleMessage(Message m) {
        if (m.what != WINDOW) return false;
        if (m.arg1 != 0) shown.add((String) m.obj);
        else shown.remove(m.obj);
        if (!shown.isEmpty() || !waitSettings) return true;
        waitSettings = false;
        Log.i(TAG, "the Wi-Fi settings closed with Wi-Fi off: the access point comes back");
        later(app, RESTORE);
        return true;
    }

    void later(Context c, int then) {
        ctx = c;
        next = then;
        tries = HANDOFF_TRIES;
        handler.removeCallbacks(this);
        handler.postDelayed(this, then == HANDOFF ? HANDOFF_MS : then == SETTINGS ? POLL_MS : DELAY_MS);
    }

    public void run() {
        if (next == HANDOFF) {
            handoff(ctx);
            return;
        }
        if (next == SETTINGS) {
            if (!waitSettings) return;
            if (settingsInFront(ctx)) {
                handler.postDelayed(this, POLL_MS);
                return;
            }
            waitSettings = false;
            Log.i(TAG, "the Wi-Fi settings closed with Wi-Fi off: the access point comes back");
        }
        restore(ctx);
    }

    static void restore(Context c) {
        try {
            WifiManager wm = (WifiManager) c.getSystemService(Context.WIFI_SERVICE);
            int client = wm.getWifiState(), ap = wm.getWifiApState();
            if (client != CLIENT_DISABLED || wifiWanted(c)) {
                Log.i(TAG, "client Wi-Fi is on again (" + client + "): the access point stays off");
                return;
            }
            if (ap == AP_ENABLING || ap == AP_ENABLED) {
                Log.i(TAG, "Wi-Fi off: an access point is already " + (ap == AP_ENABLED ? "up" : "starting")
                        + " (mode " + wm.getWifiApMode() + ")");
                return;
            }
            if (!wireless(c)) {
                Log.i(TAG, "Wi-Fi off: no wireless CarPlay or Android Auto here, the access point stays off");
                return;
            }
            handoff = true;
            boolean r = wm.setWifiApEnabledForConnectivity(wm.getWifiApConfiguration(), true);
            if (!r) handoff = false;
            Log.i(TAG, "Wi-Fi off: projection access point started: " + r);
        } catch (Throwable t) {
            handoff = false;
            Log.e(TAG, "restore failed: " + t);
        }
    }

    /** Wi-Fi was on before the restart: the access point the firmware starts at boot makes way for client Wi-Fi */
    static void toClient(Context c) {
        try {
            WifiManager wm = (WifiManager) c.getSystemService(Context.WIFI_SERVICE);
            int client = wm.getWifiState(), ap = wm.getWifiApState();
            if (client == CLIENT_ENABLING || client == CLIENT_ENABLED) return;
            if (ap == AP_DISABLING) {
                clientNext = true;
            } else if (ap == AP_ENABLING || ap == AP_ENABLED) {
                clientNext = true;
                Log.i(TAG, "Wi-Fi was on before the restart: the access point makes way for it: "
                        + wm.setWifiApEnabledForConnectivity(wm.getWifiApConfiguration(), false));
            } else {
                Log.i(TAG, "Wi-Fi was on before the restart: client Wi-Fi on: " + wm.setWifiEnabled(true));
            }
        } catch (Throwable t) {
            clientNext = false;
            Log.e(TAG, "client Wi-Fi not back: " + t);
        }
    }

    /** the projection access point this started is up: the phone that waits for it is asked to join */
    void handoff(Context c) {
        try {
            WifiManager wm = (WifiManager) c.getSystemService(Context.WIFI_SERVICE);
            if (!wm.isWifiApEnabled() || wm.getWifiApMode() != AP_MODE_CONNECTIVITY) return;
            if (!hasAddress(WLAN)) {
                if (--tries > 0) handler.postDelayed(this, HANDOFF_MS);
                else Log.i(TAG, WLAN + " has no address: no phone asked to join the access point");
                return;
            }
            if (service == null) return;
            if (com.daudio.app.phoneprojection.d.dV()) {
                Log.i(TAG, "a projection is on already: no phone asked to join the access point");
                return;
            }
            BluetoothDevice p = phone();
            if (p == null) {
                Log.i(TAG, "no phone connected over Bluetooth: the next one to connect joins the access point");
                return;
            }
            Log.i(TAG, "phone " + p.getName() + " asked to join the access point");
            ((WirelessPhoneProjectionService) service).f(p.getAddress(), null);
        } catch (Throwable t) {
            Log.e(TAG, "phone not asked: " + t);
        }
    }

    /** the phone whose projection Bluetooth channel is up (it asked for projection already), else one connected */
    static BluetoothDevice phone() {
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null) return null;
        com.daudio.app.phoneprojection.c.b bt = com.daudio.app.phoneprojection.c.b.gu();
        if (bt == null) return null;
        BluetoothDevice connected = null;
        for (BluetoothDevice d : a.getBondedDevices()) {
            String s = d.getAddress();
            if (bt.r(s)) return d;
            if (connected == null && bt.k(s)) connected = d;
        }
        return connected;
    }

    /** the interface has the IPv4 address the car's start request carries (GalReceiver's host lookup) */
    static boolean hasAddress(String name) {
        try {
            NetworkInterface n = NetworkInterface.getByName(name);
            if (n == null) return false;
            for (Enumeration<InetAddress> e = n.getInetAddresses(); e.hasMoreElements(); ) {
                InetAddress x = e.nextElement();
                if (x instanceof Inet4Address && x.isSiteLocalAddress()) return true;
            }
        } catch (Throwable t) {
            Log.e(TAG, WLAN + " address: " + t);
        }
        return false;
    }

    /** the owner turned client Wi-Fi on: WifiService saves wifi_on before the state machine acts on it */
    static boolean wifiWanted(Context c) {
        try {
            int on = Settings.Global.getInt(c.getContentResolver(), WIFI_ON, 0);
            return on == 1 || on == 2;
        } catch (Throwable t) {
            return false;
        }
    }

    /** WifiService's mWirelessSupported: the unit has wireless CarPlay or Android Auto */
    static boolean wireless(Context c) {
        PackageManager pm = c.getPackageManager();
        for (String f : WIRELESS)
            if (pm.hasSystemFeature(f)) return true;
        return false;
    }

    /** the Wi-Fi settings show: one of their windows does, or they are in front (their window may not be reported
     *  yet: the screen turns the access point off as it resumes, before its window shows) */
    static boolean settingsShown(Context c) {
        return !shown.isEmpty() || settingsInFront(c);
    }

    /** the stock Wi-Fi settings screen is in front (PhoneProjection runs as system, which may list tasks) */
    static boolean settingsInFront(Context c) {
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            List<ActivityManager.RunningTaskInfo> t = am.getRunningTasks(1);
            return t != null && !t.isEmpty() && t.get(0).topActivity != null
                    && WIFI_SETTINGS.equals(t.get(0).topActivity.getPackageName());
        } catch (Throwable t) {
            Log.e(TAG, "foreground: " + t);
            return false;
        }
    }

    /** the firmware's window visibility, on a binder thread: the Wi-Fi settings' windows go to the main thread */
    static final class Windows extends ExtendedWindowManager.WindowVisibilityListener {
        @Override
        public void notifyWindowVisibility(ComponentName cn, boolean visible) {
            NemWifiAp s = self;
            if (s == null || cn == null || !WIFI_SETTINGS.equals(cn.getPackageName())) return;
            s.handler.obtainMessage(WINDOW, visible ? 1 : 0, 0, cn.getClassName()).sendToTarget();
        }
    }
}
