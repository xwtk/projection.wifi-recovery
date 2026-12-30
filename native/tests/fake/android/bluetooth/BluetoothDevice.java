package android.bluetooth;

public class BluetoothDevice {
    final String address;

    public BluetoothDevice(String address) {
        this.address = address;
    }

    public String getAddress() {
        return address;
    }

    public String getName() {
        return "phone";
    }
}
