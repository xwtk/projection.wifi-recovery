package com.daudio.app.phoneprojection;

public class d {
    public static boolean on;
    /** what happens on another thread the next time it is asked */
    public static Runnable meanwhile;

    public static boolean dV() {
        Runnable r = meanwhile;
        meanwhile = null;
        if (r != null) r.run();
        return on;
    }

    public static int ea() {
        return 0;
    }
}
