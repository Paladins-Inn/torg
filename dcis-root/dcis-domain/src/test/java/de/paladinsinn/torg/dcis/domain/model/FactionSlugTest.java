/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.UUID;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class FactionSlugTest {
    @ParameterizedTest
    @ValueSource(strings = {"delphi-council", "a1", "other-faction", "x--y", "a-"})
    void acceptsSlugs(final String slug) {
        assertThat(FactionSlug.isValid(slug)).isTrue();
    }

    @Test
    void acceptsSlugsOfTheMaximumLength() {
        assertThat(FactionSlug.isValid("a" + "b".repeat(62))).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "a3f1b2c4-0000-4000-8000-000000000001", // UUID shape that begins with a letter
            "1abc", // starts with a digit
            "A-b", // upper case
            "delphi-Council", // upper case inside
            "a", // one character
            "-x", // starts with a hyphen
            "delphi council", // blank inside
            "delphi_council" // underscore
    })
    void rejectsNoSlugs(final String slug) {
        assertThat(FactionSlug.isValid(slug)).isFalse();
    }

    @Test
    void rejectsSlugsLongerThan63Characters() {
        assertThat(FactionSlug.isValid("a" + "b".repeat(63))).isFalse();
    }

    @Test
    void rejectsEveryRandomUuid() {
        for (int i = 0; i < 100; i++) {
            assertThat(FactionSlug.isValid(UUID.randomUUID().toString())).isFalse();
        }
    }

    @Test
    void uuidPatternMatchesExactlyTheLowerCaseUuidShape() {
        Pattern uuid = Pattern.compile(FactionSlug.UUID_PATTERN);

        assertThat(uuid.matcher("a3f1b2c4-0000-4000-8000-000000000001").matches()).isTrue();
        assertThat(uuid.matcher("A3F1B2C4-0000-4000-8000-000000000001").matches()).isFalse();
        assertThat(uuid.matcher("delphi-council").matches()).isFalse();
        assertThat(uuid.matcher("a3f1b2c4-0000-4000-8000-0000000000011").matches()).isFalse();
    }

    @Test
    void theReservedSlugIsNew() {
        assertThat(FactionSlug.RESERVED).containsExactly("new");
    }

    @Test
    void rejectsEveryReservedSlug() {
        Pattern slug = Pattern.compile(FactionSlug.PATTERN);
        for (String reserved : FactionSlug.RESERVED) {
            assertThat(FactionSlug.isValid(reserved)).as(reserved).isFalse();
            assertThat(slug.matcher(reserved).matches()).as(reserved).isFalse();
            assertThat(FactionSlug.isReserved(reserved)).as(reserved).isTrue();
        }
        assertThat(FactionSlug.isReserved("news")).isFalse();
        assertThat(FactionSlug.isReserved(null)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"news", "newt", "renew", "new-faction", "faction-new", "ne"})
    void acceptsSlugsThatOnlyContainAReservedSlug(final String slug) {
        assertThat(FactionSlug.isValid(slug)).isTrue();
    }

    @Test
    void patternIsTheSlugRule() {
        assertThat(FactionSlug.PATTERN).isEqualTo(
                "(?![0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$)(?!(?:new)$)[a-z][a-z0-9-]{1,62}");
        assertThat(FactionSlug.UUID_PATTERN).isEqualTo(
                "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
        assertThat(FactionSlug.MAX_LENGTH).isEqualTo(63);
    }
}
