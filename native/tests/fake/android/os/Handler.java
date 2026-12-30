package android.os;

import java.util.ArrayList;
import java.util.List;

/** Runs on the test's clock (SystemClock.now): Handler.until(ms) runs what is due by then. */
public class Handler {
    public interface Callback {
        boolean handleMessage(Message m);
    }

    static final class Due {
        long at;
        Message m;
        Runnable run;
        Handler by;
    }

    static final List<Due> due = new ArrayList<Due>();
    final Callback cb;

    public Handler(Looper l, Callback cb) {
        this.cb = cb;
    }

    public final boolean postDelayed(Runnable r, long ms) {
        Due d = new Due();
        d.at = SystemClock.now + ms;
        d.run = r;
        d.by = this;
        due.add(d);
        return true;
    }

    public final void removeCallbacks(Runnable r) {
        for (int i = due.size(); i-- > 0; )
            if (due.get(i).run == r && due.get(i).by == this) due.remove(i);
    }

    public final boolean sendMessageDelayed(final Message m, long ms) {
        postDelayed(new Runnable() {
            public void run() {
                m.sendToTarget();
            }
        }, ms);
        due.get(due.size() - 1).m = m;
        return true;
    }

    public final void removeMessages(int what) {
        for (int i = due.size(); i-- > 0; )
            if (due.get(i).m != null && due.get(i).m.what == what && due.get(i).by == this) due.remove(i);
    }

    public final Message obtainMessage(int what, int arg1, int arg2, Object obj) {
        Message m = new Message();
        m.what = what;
        m.arg1 = arg1;
        m.obj = obj;
        m.to = this;
        return m;
    }

    public static void clear() {
        due.clear();
    }

    public static void until(long ms) {
        while (true) {
            Due next = null;
            for (Due d : due)
                if (d.at <= ms && (next == null || d.at < next.at)) next = d;
            if (next == null) break;
            due.remove(next);
            SystemClock.now = Math.max(SystemClock.now, next.at);
            next.run.run();
        }
        SystemClock.now = ms;
    }
}
