/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The time zones of user profiles and briefings (ADR-044): known IANA region ids only, UTC by default, kept on changes
 * without a zone.
 */
class TimeZoneDomainTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    private final UserProfilePolicy profiles = new UserProfilePolicy();
    private final BriefingPolicy briefings = new BriefingPolicy();

    @Test
    void onlyKnownRegionIdsOfAtMostSixtyFourCharactersAreTimeZones() {
        assertThat(TimeZoneIds.isKnown("Europe/Berlin")).isTrue();
        assertThat(TimeZoneIds.isKnown("UTC")).isTrue();
        assertThat(TimeZoneIds.isKnown(null)).isFalse();
        assertThat(TimeZoneIds.isKnown("")).isFalse();
        assertThat(TimeZoneIds.isKnown("Mars/Olympus_Mons")).isFalse();
        assertThat(TimeZoneIds.isKnown("+02:00")).isFalse();
        assertThat(TimeZoneIds.isKnown("Europe/" + "x".repeat(60))).isFalse();
    }

    @Test
    void anUnknownOrMissingZoneBecomesUtc() {
        assertThat(TimeZoneIds.orUtc(" America/New_York ")).isEqualTo("America/New_York");
        assertThat(TimeZoneIds.orUtc(null)).isEqualTo(TimeZoneIds.UTC);
        assertThat(TimeZoneIds.orUtc("  ")).isEqualTo(TimeZoneIds.UTC);
        assertThat(TimeZoneIds.orUtc("Mars/Olympus_Mons")).isEqualTo(TimeZoneIds.UTC);
    }

    @Test
    void aNewProfileTakesTheZoneOfTheBrowserOrUtc() {
        assertThat(UserProfile.newFor(ISSUER, "s", "syn-user", null, null, Set.of(), "Europe/Berlin", CLOCK)
                .getTimeZone()).isEqualTo("Europe/Berlin");
        assertThat(UserProfile.newFor(ISSUER, "s", "syn-user", null, null, Set.of(), "Mars/Olympus_Mons", CLOCK)
                .getTimeZone()).isEqualTo("UTC");
        assertThat(UserProfile.newFor(ISSUER, "s", "syn-user", null, null, Set.of(), CLOCK).getTimeZone())
                .isEqualTo("UTC");
    }

    @Test
    void aProfileWithoutZoneShowsUtc() {
        assertThat(UserProfile.builder().build().getTimeZone()).isEqualTo("UTC");
    }

    @Test
    void theOwnerChangesTheZoneAndAChangeWithoutZoneKeepsIt() {
        UserProfile profile = UserProfile.newFor(ISSUER, "s", "syn-user", null, null, Set.of(), "Europe/Berlin",
                CLOCK);

        UserProfile moved = profile.withDetails("SYN User", false, Set.of(), " Asia/Tokyo ", CLOCK);
        UserProfile kept = moved.withDetails("SYN User", true, Set.of(), CLOCK);

        assertThat(moved.getTimeZone()).isEqualTo("Asia/Tokyo");
        assertThat(kept.getTimeZone()).isEqualTo("Asia/Tokyo");
    }

    @Test
    void anUnknownZoneOfAProfileIsAViolation() {
        UserProfile profile = UserProfile.newFor(ISSUER, "s", "syn-user", "SYN User", null, Set.of(), CLOCK);

        assertThat(profiles.violationsOf(profile)).isEmpty();
        assertThat(profiles.violationsOf(profile.withDetails("SYN User", false, Set.of(), "Mars/Base", CLOCK)))
                .containsExactly(Violation.of("timeZone", Violation.TIME_ZONE));
    }

    @Test
    void aBriefingWithoutZoneUsesUtcAndAnUnknownZoneIsAViolation() {
        Briefing briefing = BriefingTest.draft();

        assertThat(briefing.getTimeZone()).isEqualTo("UTC");
        assertThat(briefings.violationsOf(briefing.toBuilder().timeZone("Europe/Berlin").build())).isEmpty();
        assertThat(briefings.violationsOf(briefing.toBuilder().timeZone("Mars/Base").build()))
                .containsExactly(Violation.of("timeZone", Violation.TIME_ZONE));
    }

    @Test
    void aNewBriefingKeepsTheZoneOfTheCommanderAndAChangeWithoutZoneKeepsTheStoredOne() {
        Briefing created = BriefingTest.draft().toBuilder().timeZone("Europe/Berlin").build()
                .asNew(BriefingTest.COMMANDER, CLOCK);
        OffsetDateTime later = OffsetDateTime.parse("2027-01-10T18:00:00Z");

        Briefing moved = created.withDetailsOf(created.toBuilder().timeZone("Asia/Tokyo").build(), CLOCK);
        Briefing kept = moved.withDetailsOf(Briefing.builder().faction(moved.getFaction()).date(later)
                .location(moved.getLocation()).maxOperatives(5).build(), CLOCK);

        assertThat(created.getTimeZone()).isEqualTo("Europe/Berlin");
        assertThat(moved.getTimeZone()).isEqualTo("Asia/Tokyo");
        assertThat(kept.getTimeZone()).isEqualTo("Asia/Tokyo");
        assertThat(kept.getDate()).isEqualTo(later);
    }

    @Test
    void theEnglishMessageNamesTheExampleZone() {
        assertThat(Violation.of("timeZone", Violation.TIME_ZONE).message())
                .isEqualTo("timeZone: The value must be a known IANA time zone id, for example Europe/Berlin.");
    }
}
