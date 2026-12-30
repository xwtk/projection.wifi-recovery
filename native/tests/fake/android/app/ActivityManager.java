package android.app;

import android.content.ComponentName;
import java.util.List;

public class ActivityManager {
    public static List<RunningTaskInfo> tasks = new java.util.ArrayList<RunningTaskInfo>();

    public static class RunningTaskInfo {
        public ComponentName topActivity;
    }

    public List<RunningTaskInfo> getRunningTasks(int max) {
        return tasks;
    }
}
