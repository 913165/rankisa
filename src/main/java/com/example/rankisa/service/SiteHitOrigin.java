package com.example.rankisa.service;

import jakarta.servlet.http.HttpServletRequest;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Collection;
import java.util.Locale;

public final class SiteHitOrigin {
    private SiteHitOrigin() {
    }

    public static boolean isLocal(HttpServletRequest request, Collection<String> extraLocalAddresses) {
        String remoteAddress = request.getRemoteAddr();
        String clientAddress = clientAddress(request, remoteAddress);
        if (isLocalAddress(clientAddress) || listed(clientAddress, extraLocalAddresses)) {
            return true;
        }
        String serverName = request.getServerName();
        return serverName != null && "localhost".equalsIgnoreCase(serverName.trim());
    }

    static boolean isLocalAddress(String address) {
        String host = normalize(address);
        if (host.isEmpty()) {
            return false;
        }
        if ("localhost".equals(host) || !host.matches("[0-9a-f:.]+")) {
            return "localhost".equals(host);
        }
        try {
            InetAddress inetAddress = InetAddress.getByName(host);
            return inetAddress.isLoopbackAddress()
                    || inetAddress.isSiteLocalAddress()
                    || inetAddress.isLinkLocalAddress()
                    || inetAddress.isAnyLocalAddress();
        } catch (UnknownHostException exception) {
            return false;
        }
    }

    private static String clientAddress(HttpServletRequest request, String remoteAddress) {
        if (!isLocalAddress(remoteAddress)) {
            return remoteAddress;
        }
        String forwarded = firstForwardedAddress(request.getHeader("X-Forwarded-For"));
        if (!forwarded.isEmpty()) {
            return forwarded;
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return remoteAddress;
    }

    private static String firstForwardedAddress(String header) {
        if (header == null || header.isBlank()) {
            return "";
        }
        int comma = header.indexOf(',');
        return (comma < 0 ? header : header.substring(0, comma)).trim();
    }

    private static boolean listed(String address, Collection<String> extraLocalAddresses) {
        if (extraLocalAddresses == null || extraLocalAddresses.isEmpty()) {
            return false;
        }
        String normalized = normalize(address);
        for (String extra : extraLocalAddresses) {
            if (normalize(extra).equals(normalized)) {
                return true;
            }
        }
        return false;
    }

    private static String normalize(String address) {
        if (address == null) {
            return "";
        }
        String host = address.trim().toLowerCase(Locale.ROOT);
        if (host.startsWith("[") && host.contains("]")) {
            host = host.substring(1, host.indexOf(']'));
        }
        int zone = host.indexOf('%');
        if (zone >= 0) {
            host = host.substring(0, zone);
        }
        if (host.startsWith("::ffff:") && host.indexOf('.', 7) > 0) {
            host = host.substring("::ffff:".length());
        }
        return host;
    }
}
