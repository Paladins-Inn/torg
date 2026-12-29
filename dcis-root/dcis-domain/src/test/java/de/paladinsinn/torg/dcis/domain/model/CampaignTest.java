/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The campaign and its rules (ADR-062). All data is synthetic. */
class CampaignTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-29T10:00:00Z"), ZoneOffset.UTC);
    private static final Campaign STORED = Campaign.builder().id(new UUID(1, 1)).version(3).slug("syn-campaign")
            .name("SYN Campaign").shortDescription("SYN text").ced(Campaign.START).heroFaction("syn-hero")
            .villainFaction("syn-villain").build();
    private final CampaignPolicy policy = new CampaignPolicy();

    @Test
    void aChangeKeepsTheIdentityAndTheSlug() {
        Campaign changed = STORED.withDetailsOf(Campaign.builder().slug("other").name("SYN New").ced(LocalDate.of(2018, 3, 1))
                .heroFaction("syn-villain").build(), CLOCK);

        assertThat(changed).isEqualTo(STORED);
        assertThat(changed.getVersion()).isEqualTo(3);
        assertThat(changed.getSlug()).isEqualTo("syn-campaign");
        assertThat(changed.getName()).isEqualTo("SYN New");
        assertThat(changed.getShortDescription()).isNull();
        assertThat(changed.getCed()).isEqualTo("2018-03-01");
        assertThat(changed.getHeroFactions()).containsExactly("syn-villain");
        assertThat(changed.getVillainFactions()).isEmpty();
        assertThat(changed.getModified()).isEqualTo(OffsetDateTime.now(CLOCK));
    }

    @Test
    void aCampaignNamesTheFactionsOfBothSides() {
        assertThat(STORED.names("syn-hero")).isTrue();
        assertThat(STORED.names("syn-villain")).isTrue();
        assertThat(STORED.names("syn-other")).isFalse();
        assertThat(STORED.isDeleted()).isFalse();
        assertThat(STORED.toBuilder().deleted(OffsetDateTime.now(CLOCK)).build().isDeleted()).isTrue();
        assertThat(Campaign.START).isEqualTo("2017-04-02");
    }

    @Test
    void aValidCampaignHasNoViolation() {
        assertThat(policy.violationsOf(STORED)).isEmpty();
        assertThat(policy.violationsOf(STORED.toBuilder().shortDescription(null).clearHeroFactions().clearVillainFactions()
                .build())).isEmpty();
    }

    @Test
    void aFactionStandsOnOneSideOnly() {
        assertThat(policy.violationsOf(STORED.toBuilder().villainFaction("syn-hero").build()))
                .containsExactly(Violation.of("villainFactions", Violation.FACTION_ON_BOTH_SIDES, "syn-hero"));
    }

    @Test
    void missingAndTooLongValuesAreViolations() {
        assertThat(policy.violationsOf(STORED.toBuilder().name(null).ced(null).build())).containsExactly(
                Violation.of("name", Violation.REQUIRED), Violation.of("ced", Violation.REQUIRED));
        assertThat(policy.violationsOf(STORED.toBuilder().name(" ").build()))
                .containsExactly(Violation.of("name", Violation.REQUIRED));
        assertThat(policy.violationsOf(STORED.toBuilder().name("x".repeat(101)).shortDescription("x".repeat(501)).build()))
                .containsExactly(Violation.of("name", Violation.LENGTH, 1, 100),
                        Violation.of("shortDescription", Violation.LENGTH, 0, 500));
        assertThat(policy.violationsOf(STORED.toBuilder().heroFaction("No Slug").build()))
                .containsExactly(Violation.of("heroFactions", Violation.PATTERN, FactionSlug.PATTERN));
    }
}
