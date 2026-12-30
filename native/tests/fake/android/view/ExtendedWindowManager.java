package android.view;

import android.content.ComponentName;
import android.content.Context;

public class ExtendedWindowManager {
    public static WindowVisibilityListener listener;

    public static class WindowVisibilityListener {
        public void notifyWindowVisibility(ComponentName cn, boolean visible) {
        }
    }

    public ExtendedWindowManager(Context c) {
    }

    public void registerWindowVisibilityListener(WindowVisibilityListener l) {
        listener = l;
    }
}
