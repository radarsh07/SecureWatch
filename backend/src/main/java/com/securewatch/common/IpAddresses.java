package com.securewatch.common;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Optional;
import java.util.regex.Pattern;

public final class IpAddresses {

    private static final Pattern IPV4 = Pattern.compile(
            "((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)");
    private static final Pattern IPV6_CHARS = Pattern.compile("[0-9a-fA-F:.]{2,45}");

    private IpAddresses() {}

    /** Returns the canonical form of an IP literal, or empty if it is not one. Never does a DNS lookup. */
    public static Optional<String> normalize(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String ip = value.trim();
        if (IPV4.matcher(ip).matches()) {
            return Optional.of(ip);
        }
        if (!ip.contains(":") || !IPV6_CHARS.matcher(ip).matches()) {
            return Optional.empty();
        }
        try {
            return Optional.of(InetAddress.getByName(ip).getHostAddress());
        } catch (UnknownHostException e) {
            return Optional.empty();
        }
    }
}
