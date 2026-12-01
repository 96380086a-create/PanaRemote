package com.panaremote.xh105;

import java.util.ArrayList;
import java.util.List;

/**
 * Encoder for the Panasonic IR protocol (48-bit Kaseikyo variant).
 *
 * IRP: {37k,432}<1,-1|1,-3>(8,-4,2:8,32:8,D:8,S:8,F:8,(D^S^F):8,1,-173)+
 *
 *  - carrier 37 kHz, time unit T = 432 µs
 *  - header: 8T mark, 4T space
 *  - bytes (LSB first): 0x02, 0x20 (Panasonic vendor id), Device, Subdevice, Function, checksum
 *  - bit "0" = 1T mark + 1T space, bit "1" = 1T mark + 3T space
 *  - stop: 1T mark, then 173T gap
 */
public final class PanasonicIr {

    public static final int CARRIER_HZ = 37000;
    private static final int T = 432;

    private PanasonicIr() {}

    /** Returns the 6 bytes that are sent on air. */
    public static int[] frameBytes(int device, int subdevice, int function) {
        int d = device & 0xFF, s = subdevice & 0xFF, f = function & 0xFF;
        return new int[]{0x02, 0x20, d, s, f, (d ^ s ^ f) & 0xFF};
    }

    /**
     * Builds the on/off pattern in microseconds for ConsumerIrManager.transmit().
     * @param frames how many times to repeat the frame (1 is enough for a single press)
     */
    public static int[] pattern(int device, int subdevice, int function, int frames) {
        List<Integer> p = new ArrayList<>();
        int[] bytes = frameBytes(device, subdevice, function);
        for (int r = 0; r < Math.max(1, frames); r++) {
            p.add(8 * T);
            p.add(4 * T);
            for (int b : bytes) {
                for (int bit = 0; bit < 8; bit++) {
                    p.add(T);
                    p.add(((b >> bit) & 1) == 1 ? 3 * T : T);
                }
            }
            p.add(T);          // stop bit
            p.add(173 * T);    // gap between frames
        }
        int[] out = new int[p.size()];
        for (int i = 0; i < out.length; i++) out[i] = p.get(i);
        return out;
    }

    /** Hex string as it is usually shown by IR tools, e.g. "40 04 0D 00 BC B1". */
    public static String describe(int device, int subdevice, int function) {
        int[] b = frameBytes(device, subdevice, function);
        StringBuilder sb = new StringBuilder();
        for (int x : b) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(String.format("%02X", x));
        }
        return sb.toString();
    }
}
