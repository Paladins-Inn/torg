/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.remote;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * The decision about public servers of the image import (ADR-042): private, loopback, link-local, multicast, cluster,
 * and other special addresses and local names are never contacted.
 */
class PublicAddressPolicyTest {
    private final PublicAddressPolicy policy = new PublicAddressPolicy(List.of());

    @ParameterizedTest
    @ValueSource(strings = {"127.0.0.1", "127.255.0.9", "10.0.0.1", "10.255.255.255", "172.16.0.1", "172.31.255.1",
        "192.168.1.1", "169.254.169.254", "169.254.0.1", "100.64.0.1", "100.127.255.254", "0.0.0.0", "0.1.2.3",
        "224.0.0.1", "239.255.255.250", "240.0.0.1", "255.255.255.255", "192.0.2.1", "198.51.100.7", "203.0.113.9",
        "198.18.0.1", "192.0.0.8", "192.88.99.1",
        "::1", "::", "fe80::1", "fc00::1", "fd12:3456::1", "ff02::1", "fec0::1", "2001:db8::1", "64:ff9b::a00:1",
        "2002:a00:1::1", "2001:0:4136:e378::1", "100::1", "::ffff:10.0.0.1", "::ffff:127.0.0.1"})
    void specialAddressesAreNotPublic(final String address) throws UnknownHostException {
        assertThat(policy.isPublic(InetAddress.getByName(address))).as(address).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"93.184.215.14", "1.1.1.1", "8.8.8.8", "172.32.0.1", "100.128.0.1", "11.0.0.1",
        "2606:4700:4700::1111", "2a00:1450:4001::200e"})
    void publicAddressesArePublic(final String address) throws UnknownHostException {
        assertThat(policy.isPublic(InetAddress.getByName(address))).as(address).isTrue();
    }

    @Test
    void configuredClusterNetworksAreNotPublic() throws UnknownHostException {
        PublicAddressPolicy cluster = new PublicAddressPolicy(java.util.Arrays.asList("11.96.0.0/12", "2a01:4f8::/32",
                " 8.8.8.8/32 ", "", null));

        assertThat(cluster.isPublic(InetAddress.getByName("11.100.1.2"))).isFalse();
        assertThat(cluster.isPublic(InetAddress.getByName("11.112.0.1"))).isTrue();
        assertThat(cluster.isPublic(InetAddress.getByName("2a01:4f8::5"))).isFalse();
        assertThat(cluster.isPublic(InetAddress.getByName("8.8.8.8"))).isFalse();
        assertThat(cluster.isPublic(InetAddress.getByName("8.8.4.4"))).isTrue();
    }

    @Test
    void anInvalidNetworkIsRefusedAtStartup() {
        for (String invalid : List.of("10.0.0.0", "10.0.0.0/33", "10.0.0.0/-1", "10.0.0.0/x", "no-host.invalid/8",
                "::/129")) {
            assertThatIllegalArgumentException().as(invalid)
                    .isThrownBy(() -> new PublicAddressPolicy(List.of(invalid)));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"localhost", "LOCALHOST", "localhost.", "intranet", "postgres", "api.localhost",
        "printer.local", "db.dcis.svc", "db.dcis.svc.cluster.local", "metadata.google.internal", "nas.home.arpa",
        "router.lan", "host.localdomain", "app.corp", "portal.intranet", ""})
    void localAndClusterNamesAreNotPublic(final String host) {
        assertThat(policy.isPublicName(host)).as(host).isFalse();
    }

    @Test
    void aMissingNameIsNotPublic() {
        assertThat(policy.isPublicName(null)).isFalse();
        assertThat(policy.isPublicName("  ")).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"images.example.org", "Images.Example.org.", "cdn.example.com", "93.184.215.14", "[::1]",
        "2606:4700::1111"})
    void namesOfPublicDomainsAndIpLiteralsAreLeftToTheAddressCheck(final String host) {
        assertThat(policy.isPublicName(host)).as(host).isTrue();
    }
}
