package com.exam.gateway.util;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;

public final class NetworkUtils {

    private static final List<String> VIRTUAL_KEYWORDS = List.of(
            "vmware", "virtualbox", "vbox", "vethernet", "hyper-v",
            "docker", "wsl", "tailscale", "zerotier", "hamachi",
            "tap-", "tun", "npcap", "loopback", "bluetooth", "virtual"
    );

    private NetworkUtils() {
    }

    public static String getLocalLanIpAddress() {
        String fallbackSiteLocal = null;
        String fallbackAny = null;

        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface nif = interfaces.nextElement();
                if (!nif.isUp() || nif.isLoopback() || nif.isVirtual() || isVirtualInterface(nif)) {
                    continue;
                }

                String nameLower = safeLower(nif.getDisplayName()) + " " + safeLower(nif.getName());
                boolean preferred = nameLower.contains("wi-fi")
                        || nameLower.contains("wifi")
                        || nameLower.contains("wlan")
                        || nameLower.contains("wireless")
                        || nameLower.contains("ethernet")
                        || nameLower.contains("eth");

                Enumeration<InetAddress> addresses = nif.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (!(addr instanceof Inet4Address)) {
                        continue;
                    }
                    if (addr.isLoopbackAddress() || addr.isLinkLocalAddress() || addr.isMulticastAddress()) {
                        continue;
                    }

                    String ip = addr.getHostAddress();
                    if (addr.isSiteLocalAddress()) {
                        if (preferred) {
                            return ip;
                        }
                        if (fallbackSiteLocal == null) {
                            fallbackSiteLocal = ip;
                        }
                    } else if (fallbackAny == null) {
                        fallbackAny = ip;
                    }
                }
            }
        } catch (SocketException ignored) {
        }

        if (fallbackSiteLocal != null) return fallbackSiteLocal;
        if (fallbackAny != null) return fallbackAny;

        try {
            InetAddress localHost = InetAddress.getLocalHost();
            if (localHost instanceof Inet4Address && !localHost.isLoopbackAddress()) {
                return localHost.getHostAddress();
            }
        } catch (Exception ignored) {
        }
        return "127.0.0.1";
    }

    private static boolean isVirtualInterface(NetworkInterface nif) {
        String combined = safeLower(nif.getName()) + " " + safeLower(nif.getDisplayName());
        for (String kw : VIRTUAL_KEYWORDS) {
            if (combined.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private static String safeLower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }
}
