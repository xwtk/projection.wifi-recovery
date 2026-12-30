package android.bluetooth;

import java.util.LinkedHashSet;
import java.util.Set;

public class BluetoothAdapter {
    public static final Set<BluetoothDevice> bonded = new LinkedHashSet<BluetoothDevice>();

    public static BluetoothAdapter getDefaultAdapter() {
        return new BluetoothAdapter();
    }

    public Set<BluetoothDevice> getBondedDevices() {
        return bonded;
    }
}
