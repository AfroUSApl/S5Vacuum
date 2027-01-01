package com.afrousapl.s5vacuum;

import java.net.*;
import java.util.Collections;

/** Is this device on the vacuum's network? No Android classes, so it can be tested on a PC. */
final class Net {
    /** "same", "other", "none" (no network at all) or "unknown" (the vacuum has a name instead of a numeric address). */
    static String with(String base) {
        try {
            String host = new URL(base).getHost();
            boolean any = false;
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback()) continue;
                for (InterfaceAddress a : n.getInterfaceAddresses()) {
                    if (!(a.getAddress() instanceof Inet4Address) || a.getAddress().isLinkLocalAddress()) continue;
                    any = true;
                    if (same(host, a.getAddress().getHostAddress(), a.getNetworkPrefixLength())) return "same";
                }
            }
            return number(host) < 0 ? "unknown" : any ? "other" : "none";
        } catch (Exception e) { return "unknown"; }
    }
    static boolean same(String host, String mine, int prefix) {
        long a = number(host), b = number(mine);
        return a >= 0 && b >= 0 && prefix >= 8 && prefix <= 30 && a >> 32 - prefix == b >> 32 - prefix;
    }
    /** -1 if it is not a numeric address. Never asks a name server. */
    private static long number(String s) {
        if (s == null || !s.matches("\\d{1,3}(\\.\\d{1,3}){3}")) return -1;
        long n = 0;
        for (String p : s.split("\\.")) { int v = Integer.parseInt(p); if (v > 255) return -1; n = n << 8 | v; }
        return n;
    }
    private Net() {}
}
