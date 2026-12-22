/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The title image of missions, reports, and notes to operatives (ADR-042), the end of a mission, and the active day of
 * a note to operatives. All data is synthetic.
 */
class TitleImageAndDateRulesTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-22T10:00:00Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);
    private static final String UPLOAD = "/images/00000000-0000-4000-8000-0000000000d1";
    private static final String EXTERNAL = "https://images.example.invalid/title.png";

    @Test
    void anImageUrlIsAnUploadOrAnHttpsUrlOfLimitedLength() {
        assertThat(ImageUrlPolicy.violationsOf("imageUrl", null, Violation.IMAGE_URL)).isEmpty();
        assertThat(ImageUrlPolicy.violationsOf("imageUrl", UPLOAD, Violation.IMAGE_URL)).isEmpty();
        assertThat(ImageUrlPolicy.violationsOf("imageUrl", EXTERNAL, Violation.IMAGE_URL)).isEmpty();
        assertThat(ImageUrlPolicy.violationsOf("imageUrl", "https://", Violation.IMAGE_URL))
                .containsExactly(Violation.of("imageUrl", Violation.IMAGE_URL));
        assertThat(ImageUrlPolicy.violationsOf("imageUrl", "https://a b", Violation.IMAGE_URL))
                .containsExactly(Violation.of("imageUrl", Violation.IMAGE_URL));
        assertThat(ImageUrlPolicy.violationsOf("imageUrl", "/images/not-a-uuid", Violation.IMAGE_URL))
                .containsExactly(Violation.of("imageUrl", Violation.IMAGE_URL));
        String tooLong = "https://" + "a".repeat(ImageUrlPolicy.MAX_LENGTH);
        assertThat(ImageUrlPolicy.violationsOf("imageUrl", tooLong, Violation.IMAGE_URL))
                .containsExactly(Violation.of("imageUrl", Violation.LENGTH, 0, ImageUrlPolicy.MAX_LENGTH));
        assertThat(ImageUrlPolicy.violationsOf("imageUrl", "x".repeat(ImageUrlPolicy.MAX_LENGTH + 1),
                Violation.IMAGE_URL)).containsExactly(
                Violation.of("imageUrl", Violation.LENGTH, 0, ImageUrlPolicy.MAX_LENGTH),
                Violation.of("imageUrl", Violation.IMAGE_URL));
        assertThat(Violation.of("imageUrl", Violation.IMAGE_URL).message()).contains("uploaded image");
        assertThat(Violation.of("imageUrl", Violation.IMAGE_FOREIGN).message()).contains("another user");
    }

    @Test
    void anUploadedImageHasOneCanonicalSpellingAndOtherVariantsAreNoUploads() {
        String upper = "/images/0000000A-000B-400C-800D-0000000000D1";
        String mixed = "/images/0000000a-000B-400c-800D-0000000000d1";
        String canonical = "/images/0000000a-000b-400c-800d-0000000000d1";

        assertThat(ImageUrlPolicy.canonical(upper)).isEqualTo(canonical);
        assertThat(ImageUrlPolicy.canonical(mixed)).isEqualTo(canonical);
        assertThat(ImageUrlPolicy.canonical(canonical)).isEqualTo(canonical);
        assertThat(ImageUrlPolicy.canonical(null)).isNull();
        assertThat(ImageUrlPolicy.canonical(EXTERNAL)).isEqualTo(EXTERNAL);
        // Variants that are no uploaded image stay as they are and are rejected by the policy.
        for (String variant : new String[]{canonical + "/", canonical + "?x=1", "/" + canonical,
                "/images/%30000000a-000b-400c-800d-0000000000d1", "/IMAGES/0000000a-000b-400c-800d-0000000000d1"}) {
            assertThat(ImageUrlPolicy.canonical(variant)).as(variant).isEqualTo(variant);
            assertThat(ImageUrlPolicy.violationsOf("imageUrl", variant, Violation.IMAGE_URL)).as(variant)
                    .containsExactly(Violation.of("imageUrl", Violation.IMAGE_URL));
        }
        assertThat(Mission.builder().build().withDetailsOf(Mission.builder().imageUrl(upper).build(), CLOCK)
                .getImageUrl()).isEqualTo(canonical);
        assertThat(Mission.builder().imageUrl(mixed).build().asNew(CLOCK).getImageUrl()).isEqualTo(canonical);
        assertThat(Report.builder().imageUrl(upper).build().asNew(UUID.randomUUID(), CLOCK).getImageUrl())
                .isEqualTo(canonical);
        assertThat(Report.builder().build().withDetailsOf(Report.builder().imageUrl(mixed).build(), CLOCK)
                .getImageUrl()).isEqualTo(canonical);
        assertThat(NoteToOperatives.builder().imageUrl(upper).build().asNew(CLOCK).getImageUrl()).isEqualTo(canonical);
        assertThat(NoteToOperatives.builder().build().withDetailsOf(NoteToOperatives.builder().imageUrl(mixed)
                .build(), CLOCK).getImageUrl()).isEqualTo(canonical);
    }

    @Test
    void thePoliciesCheckTheTitleImage() {
        Mission mission = Mission.builder().name("SYN Mission").description("SYN").successCriteria("SYN")
                .goodSuccessCriteria("SYN").outstandingSuccessCriteria("SYN").start(NOW).faction("syn-alpha")
                .imageUrl("ftp://images.example.invalid/a.png").build();
        Report report = Report.builder().name("SYN Report").faction("syn-alpha").date(NOW)
                .success(ReportSuccess.SUCCESS).imageUrl("ftp://images.example.invalid/a.png").build();
        NoteToOperatives note = NoteToOperatives.builder().name("SYN Note").description("SYN").publishDate(NOW)
                .start(NOW).imageUrl("ftp://images.example.invalid/a.png").build();

        assertThat(new MissionPolicy().violationsOf(mission)).containsExactly(
                Violation.of("imageUrl", Violation.IMAGE_URL));
        assertThat(new ReportPolicy().violationsOf(report)).containsExactly(
                Violation.of("imageUrl", Violation.IMAGE_URL));
        assertThat(new NoteToOperativesPolicy().violationsOf(note)).containsExactly(
                Violation.of("imageUrl", Violation.IMAGE_URL));
        assertThat(new MissionPolicy().violationsOf(mission.toBuilder().imageUrl(UPLOAD).build())).isEmpty();
    }

    @Test
    void theChangesTakeTheTitleImage() {
        assertThat(Mission.builder().imageUrl(UPLOAD).build()
                .withDetailsOf(Mission.builder().imageUrl(EXTERNAL).build(), CLOCK).getImageUrl()).isEqualTo(EXTERNAL);
        assertThat(Report.builder().imageUrl(UPLOAD).build()
                .withDetailsOf(Report.builder().build(), CLOCK).getImageUrl()).isNull();
        assertThat(NoteToOperatives.builder().build()
                .withDetailsOf(NoteToOperatives.builder().imageUrl(UPLOAD).build(), CLOCK).getImageUrl())
                .isEqualTo(UPLOAD);
    }

    @Test
    void aMissionHasEndedWhenTheEndOfItsPeriodIsReached() {
        Mission mission = Mission.builder().start(NOW).period(Period.ofMonths(3)).build();

        assertThat(mission.hasEndedAt(NOW)).isFalse();
        assertThat(mission.hasEndedAt(NOW.plusMonths(3).minusSeconds(1))).isFalse();
        assertThat(mission.hasEndedAt(NOW.plusMonths(3))).isTrue();
        assertThat(Mission.builder().start(null).build().hasEndedAt(NOW)).isFalse();
    }

    @Test
    void aNoteIsActiveOnEveryDayThatItsValidityTouches() {
        NoteToOperatives note = NoteToOperatives.builder().start(NOW).period(Period.ofDays(2)).build();

        assertThat(note.isActiveOn(NOW.minusDays(1))).isFalse();
        assertThat(note.isActiveOn(NOW.withHour(0))).isTrue();
        assertThat(note.isActiveOn(NOW.plusDays(2).withHour(9))).isTrue();
        assertThat(note.isActiveOn(NOW.plusDays(3).withHour(0))).isFalse();
        assertThat(NoteToOperatives.builder().start(null).build().isActiveOn(NOW)).isFalse();
    }
}
