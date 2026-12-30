package com.daudio.app.phoneprojection.wireless.service;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.phoneprojection.WLDeviceInfo;
import com.daudio.app.phoneprojection.d;
import com.daudio.app.phoneprojection.wireless.info.WPPDeviceStatusInfo;

public class WirelessPhoneProjectionService extends Context {
    public static int asked, connected;
    static WPPDeviceStatusInfo session = new WPPDeviceStatusInfo();
    /** the time limit c() sets right before connectPP() runs */
    static boolean connecting;
    /** it turns the phone down: auto-connect off, or Android Auto ended on the car */
    static boolean declines;

    public void f(String address, String none) {
        asked++;
        connecting = true;
    }

    static WPPDeviceStatusInfo e(WirelessPhoneProjectionService s) {
        return session;
    }

    /** the automatic connect */
    static void a(WirelessPhoneProjectionService s, WLDeviceInfo i, int ready) {
        if (i == null || ready != 1) throw new IllegalArgumentException();
        connected++;
        connecting = !declines;
    }

    final boolean nemConnecting() {
        return connecting;
    }

    /** i.requestWLDeviceReadyStatusUpdate as the delta leaves it, around the stock handling (a's); apUp, when an access
     *  point comes up while that runs */
    void ready(WLDeviceInfo i, int ready, Runnable apUp) {
        boolean noAp = NemWifiAp.asking(i);
        boolean up = WifiManager.it.ap == 13 && WifiManager.it.mode == 2;
        if (ready == 1 && up && !d.on && session.device < 2 && i.getWLDType() == 2) a(this, i, 1);
        if (apUp != null) apUp.run();
        NemWifiAp.asked(i, ready, noAp);
    }
}
