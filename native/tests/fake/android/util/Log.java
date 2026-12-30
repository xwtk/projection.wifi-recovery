package android.util;

public class Log {
    public static final java.util.List<String> said = new java.util.ArrayList<String>();

    public static int i(String tag, String s) {
        said.add(s);
        return 0;
    }

    public static int e(String tag, String s) {
        throw new AssertionError(s);
    }
}
