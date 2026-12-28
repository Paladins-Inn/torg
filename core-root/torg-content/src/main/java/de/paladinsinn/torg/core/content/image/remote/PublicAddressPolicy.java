/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.remote;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Decides whether a host and its addresses belong to a public server (ADR-042). The image import
 * contacts only public servers, so a URL can never reach the cluster, the pod, the cloud metadata service, or the
 * private network: server-side request forgery.
 *
 * <p>Not public are: the unspecified, loopback, link-local, site-local (private), unique-local, multicast, broadcast,
 * shared (carrier-grade NAT), benchmark, documentation, and reserved networks of IPv4 and IPv6, the IPv6 transition
 * networks that embed an IPv4 address (NAT64, 6to4, Teredo; a mapped address counts as its IPv4 address), and the
 * networks of the configuration, for example the pod and service networks of the cluster. Host names without a dot
 * and the names of local and cluster domains are not public either, whatever they resolve to.</p>
 */
public class PublicAddressPolicy {
    /** The networks that are never public. */
    static final List<String> BLOCKED_CIDRS = List.of(
            // IPv4
            "0.0.0.0/8", "10.0.0.0/8", "100.64.0.0/10", "127.0.0.0/8", "169.254.0.0/16", "172.16.0.0/12",
            "192.0.0.0/24", "192.0.2.0/24", "192.88.99.0/24", "192.168.0.0/16", "198.18.0.0/15", "198.51.100.0/24",
            "203.0.113.0/24", "224.0.0.0/4", "240.0.0.0/4",
            // IPv6; Java reads an IPv4-mapped address (::ffff:0:0/96) as the IPv4 address, so the IPv4 rules apply.
            "::/128", "::1/128", "64:ff9b::/96", "64:ff9b:1::/48", "100::/64", "2001::/32",
            "2001:2::/48", "2001:db8::/32", "2001:10::/28", "2002::/16", "fc00::/7", "fe80::/10", "fec0::/10",
            "ff00::/8");

    /** Host name suffixes of local and cluster domains. */
    private static final Set<String> LOCAL_SUFFIXES = Set.of(".localhost", ".local", ".localdomain", ".internal",
            ".svc", ".cluster.local", ".home.arpa", ".lan", ".intranet", ".corp");

    private final List<Network> blocked;

    /**
     * @param additionalNetworks further networks in CIDR notation that are never public, for example the pod and
     *                           service networks of the cluster; blank entries are ignored.
     * @throws IllegalArgumentException if a network is no valid CIDR notation.
     */
    public PublicAddressPolicy(final Collection<String> additionalNetworks) {
        List<Network> networks = new ArrayList<>();
        BLOCKED_CIDRS.forEach(cidr -> networks.add(Network.parse(cidr)));
        additionalNetworks.stream().filter(cidr -> cidr != null && !cidr.isBlank())
                .forEach(cidr -> networks.add(Network.parse(cidr)));
        this.blocked = List.copyOf(networks);
    }

    /**
     * @param host the host of a URL; an IPv6 literal may be enclosed in brackets.
     * @return {@code true} if the name may belong to a public server: it has a dot and names no local or cluster
     *         domain. An IP literal is decided by {@link #isPublic(InetAddress)}.
     */
    public boolean isPublicName(final String host) {
        if (host == null || host.isBlank()) {
            return false;
        }
        String name = host.toLowerCase(Locale.ROOT);
        if (name.startsWith("[") || name.indexOf(':') >= 0) {
            // An IPv6 literal: the address decides.
            return true;
        }
        if (name.endsWith(".")) {
            name = name.substring(0, name.length() - 1);
        }
        if (name.indexOf('.') < 0) {
            return false;
        }
        String checked = name;
        return LOCAL_SUFFIXES.stream().noneMatch(checked::endsWith);
    }

    /**
     * @param address a resolved address.
     * @return {@code true} if the address belongs to a public server.
     */
    public boolean isPublic(final InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) {
            return false;
        }
        byte[] bytes = address.getAddress();
        return blocked.stream().noneMatch(network -> network.contains(bytes));
    }

    /**
     * A network in CIDR notation.
     *
     * @param address the address of the network.
     * @param prefix  the length of the prefix in bits.
     */
    @SuppressWarnings("java:S6218") // private record that is never compared, hashed, or printed
    private record Network(byte[] address, int prefix) {
        private static final int BITS_PER_BYTE = 8;
        private static final int BYTE_MASK = 0xFF;
        private static final Pattern IP_LITERAL = Pattern.compile("[0-9A-Fa-f:.]+");

        static Network parse(final String cidr) {
            int slash = cidr.indexOf('/');
            if (slash < 0) {
                throw new IllegalArgumentException("Network without prefix length: " + cidr);
            }
            String literal = cidr.substring(0, slash).trim();
            if (!IP_LITERAL.matcher(literal).matches()) {
                throw new IllegalArgumentException("Network is no IP literal: " + cidr);
            }
            try {
                // Only literals: InetAddress resolves nothing for them.
                byte[] address = InetAddress.getByName(literal).getAddress();
                int prefix = Integer.parseInt(cidr.substring(slash + 1).trim());
                if (prefix < 0 || prefix > address.length * BITS_PER_BYTE) {
                    throw new IllegalArgumentException("Prefix length out of range: " + cidr);
                }
                return new Network(address, prefix);
            } catch (UnknownHostException | NumberFormatException e) {
                throw new IllegalArgumentException("No network in CIDR notation: " + cidr, e);
            }
        }

        boolean contains(final byte[] candidate) {
            if (candidate.length != address.length) {
                return false;
            }
            int full = prefix / BITS_PER_BYTE;
            for (int i = 0; i < full; i++) {
                if (candidate[i] != address[i]) {
                    return false;
                }
            }
            int rest = prefix % BITS_PER_BYTE;
            if (rest == 0) {
                return true;
            }
            int mask = (BYTE_MASK << (BITS_PER_BYTE - rest)) & BYTE_MASK;
            return (candidate[full] & mask) == (address[full] & mask);
        }
    }
}
