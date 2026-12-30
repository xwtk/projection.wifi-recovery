package android.phoneprojection;

public class WLDeviceInfo {
    public int type = 2, transfer = 1;
    public boolean accepted = true;

    public String getWLDevBtAddr() {
        return "phone";
    }

    public int getWLDType() {
        return type;
    }

    public int getWLTransferType() {
        return transfer;
    }

    public boolean getWLDInitPopup() {
        return accepted;
    }
}
