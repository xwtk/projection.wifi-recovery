package android.provider;

import android.content.ContentResolver;

public class Settings {
    public static class Global {
        public static int wifiOn;

        public static int getInt(ContentResolver r, String name, int none) {
            return wifiOn;
        }
    }
}
