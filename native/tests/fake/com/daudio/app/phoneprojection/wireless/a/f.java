package com.daudio.app.phoneprojection.wireless.a;

import android.content.Context;
import android.phoneprojection.WLDeviceInfo;

public class f {
    public static WLDeviceInfo known;

    public static WLDeviceInfo a(Context c, String address, String serial, int user) {
        return address.equals("phone") ? known : null;
    }
}
