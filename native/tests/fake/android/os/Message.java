package android.os;

public class Message {
    public int what, arg1;
    public Object obj;
    Handler to;

    public void sendToTarget() {
        to.cb.handleMessage(this);
    }
}
