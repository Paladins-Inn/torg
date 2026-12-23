/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OperativeProfilePolicyTest {
    private final OperativeProfilePolicy policy = new OperativeProfilePolicy();

    @Test
    void defaultsAreValid() {
        assertThat(policy.violationsOf(Operative.builder().build())).isEmpty();
    }

    @Test
    void validProfilesPass() {
        Operative operative = Operative.builder()
                .faction("delphi-council").cosm("living-land2").occupation("x".repeat(100))
                .portraitUrl("/images/" + UUID.randomUUID())
                .build();

        assertThat(policy.violationsOf(operative)).isEmpty();
        assertThat(policy.violationsOf(operative.toBuilder().portraitUrl("https://example.org/a.png").build()))
                .isEmpty();
        assertThat(policy.violationsOf(operative.toBuilder().occupation(null).portraitUrl(null).build())).isEmpty();
    }

    @Test
    void slugsAreRequired() {
        assertThat(policy.violationsOf(Operative.builder().faction(null).cosm("").build()))
                .extracting(Violation::field, Violation::code)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("faction", Violation.REQUIRED),
                        org.assertj.core.groups.Tuple.tuple("cosm", Violation.REQUIRED));
    }

    @Test
    void slugsMustMatchThePattern() {
        assertThat(policy.violationsOf(Operative.builder().faction("Delphi Council").cosm("-core").build()))
                .extracting(Violation::field, Violation::code)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("faction", Violation.SLUG),
                        org.assertj.core.groups.Tuple.tuple("cosm", Violation.SLUG));
    }

    @Test
    void slugsAreLimitedTo128Characters() {
        Operative operative = Operative.builder().cosm("a".repeat(129)).build();

        assertThat(policy.violationsOf(operative)).singleElement().satisfies(violation -> {
            assertThat(violation.field()).isEqualTo("cosm");
            assertThat(violation.code()).isEqualTo(Violation.LENGTH);
            assertThat(violation.args()).containsExactly(1, 128);
        });
        assertThat(policy.violationsOf(Operative.builder().cosm("a".repeat(128)).build())).isEmpty();
    }

    @Test
    void veryLongSlugsAreRejectedWithoutOverflowingTheStack() {
        // The length check does not stop the pattern check, so the pattern must cope with any length.
        Operative operative = Operative.builder().cosm("a-".repeat(500_000) + "a").build();

        assertThat(policy.violationsOf(operative)).singleElement().satisfies(violation -> {
            assertThat(violation.field()).isEqualTo("cosm");
            assertThat(violation.code()).isEqualTo(Violation.LENGTH);
        });
    }

    @Test
    void occupationIsLimitedTo100Characters() {
        assertThat(policy.violationsOf(Operative.builder().occupation("x".repeat(101)).build()))
                .singleElement().satisfies(violation -> {
                    assertThat(violation.field()).isEqualTo("occupation");
                    assertThat(violation.code()).isEqualTo(Violation.LENGTH);
                    assertThat(violation.args()).containsExactly(0, 100);
                });
    }

    @Test
    void portraitsMustBeUploadsOrHttpsUrls() {
        for (String invalid : new String[] {"http://example.org/a.png", "https://", "/images/not-a-uuid",
                "/images/" + UUID.randomUUID() + "/x", "javascript:alert(1)", "https://example.org/a b"}) {
            assertThat(policy.violationsOf(Operative.builder().portraitUrl(invalid).build()))
                    .as(invalid)
                    .extracting(Violation::code).containsExactly(Violation.PORTRAIT_URL);
        }
    }

    @Test
    void portraitUrlsAreLimitedTo500Characters() {
        String url = "https://example.org/" + "a".repeat(481);

        assertThat(url).hasSize(501);
        assertThat(policy.violationsOf(Operative.builder().portraitUrl(url).build()))
                .singleElement().satisfies(violation -> {
                    assertThat(violation.code()).isEqualTo(Violation.LENGTH);
                    assertThat(violation.args()).containsExactly(0, 500);
                });
        assertThat(policy.violationsOf(Operative.builder().portraitUrl(url.substring(0, 500)).build())).isEmpty();
    }
}
