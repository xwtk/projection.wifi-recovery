package android.content;

public class Intent {
    final String action;
    final int state;

    public Intent(String action, int state) {
        this.action = action;
        this.state = state;
    }

    public String getAction() {
        return action;
    }

    public int getIntExtra(String name, int none) {
        return state;
    }
}
