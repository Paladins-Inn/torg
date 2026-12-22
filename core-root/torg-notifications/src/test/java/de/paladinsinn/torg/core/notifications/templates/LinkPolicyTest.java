/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class LinkPolicyTest {
    @Test
    void allowsHttpsToConfiguredHostsAndMailto() {
        var policy = new LinkPolicy(Set.of("DCIS.example.org"));
        assertThat(policy.allows("https://dcis.example.org/a")).isTrue();
        assertThat(policy.allows("HTTPS://DCIS.EXAMPLE.ORG/a")).isTrue();
        assertThat(policy.allows("mailto:orga@example.org")).isTrue();
        assertThat(policy.allows("https://evil.example.net/")).isFalse();
        assertThat(policy.allows("http://dcis.example.org/")).isFalse();
        assertThat(policy.allows("javascript:alert(1)")).isFalse();
        assertThat(policy.allows("/relative")).isFalse();
        assertThat(policy.allows("https:/no-host")).isFalse();
        assertThat(policy.allows("https://exa mple.org/")).isFalse();
    }

    @Test
    void allowsEveryHttpsHostWithoutConfiguredHosts() {
        assertThat(new LinkPolicy(Set.of()).allows("https://any.example.net/")).isTrue();
    }
}
