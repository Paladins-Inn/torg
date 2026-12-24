/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.systeminformation;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SystemInformationTest {
    private static final OffsetDateTime START = OffsetDateTime.parse("2026-12-24T00:00:00+01:00");
    private static final OffsetDateTime END = OffsetDateTime.parse("2026-12-26T23:59:59+01:00");
    private final UUID id = UUID.randomUUID();

    private SystemInformation message(final OffsetDateTime start, final OffsetDateTime end,
                                      final SystemInformationStatus status) {
        var texts = new LinkedHashMap<String, String>();
        texts.put("en", "Maintenance");
        texts.put("de", "Wartung");
        return SystemInformation.builder().id(id).texts(texts).start(start).end(end).status(status).version(3L)
                .created(OffsetDateTime.parse("2026-12-23T10:00:00.123456Z"))
                .modified(OffsetDateTime.parse("2026-12-23T11:00:00Z"))
                .archived(null).build();
    }

    @Test
    void normalisesTheTimestampsToUtcInSeconds() {
        var message = message(START, END, SystemInformationStatus.CURRENT);

        assertThat(message.getStart()).isEqualTo(OffsetDateTime.parse("2026-12-23T23:00:00Z"));
        assertThat(message.getEnd()).isEqualTo(OffsetDateTime.parse("2026-12-26T22:59:59Z"));
        assertThat(message.getCreated()).isEqualTo(OffsetDateTime.parse("2026-12-23T10:00:00Z"));
        assertThat(message.getModified()).isEqualTo(OffsetDateTime.parse("2026-12-23T11:00:00Z"));
        assertThat(message.getArchived()).isNull();
        assertThat(message.getVersion()).isEqualTo(3L);
        assertThat(message.getId()).isEqualTo(id);
        assertThat(SystemInformation.utc(null)).isNull();
    }

    @Test
    void copiesTheTextsUnmodifiableInTheirOrder() {
        var texts = new LinkedHashMap<String, String>();
        texts.put("de", "Wartung");
        texts.put("en", "Maintenance");
        var message = SystemInformation.builder().texts(texts).build();
        texts.put("fr", "Maintenance");

        assertThat(message.getTexts()).containsExactly(Map.entry("de", "Wartung"), Map.entry("en", "Maintenance"));
        assertThatThrownBy(() -> message.getTexts().put("es", "x")).isInstanceOf(UnsupportedOperationException.class);
        assertThat(SystemInformation.builder().build().getTexts()).isEmpty();
    }

    @Test
    void aMessageWithoutStatusIsCurrent() {
        assertThat(SystemInformation.builder().build().getStatus()).isEqualTo(SystemInformationStatus.CURRENT);
        assertThat(SystemInformation.builder().build().isCurrent()).isTrue();
        assertThat(message(null, null, SystemInformationStatus.ARCHIVED).isCurrent()).isFalse();
    }

    @Test
    void isShownOnlyWhileCurrentAndWithinTheWindow() {
        var message = message(START, END, SystemInformationStatus.CURRENT);

        assertThat(message.isShownAt(START.minusSeconds(1))).isFalse();
        assertThat(message.isShownAt(START)).isTrue();
        assertThat(message.isShownAt(END)).isTrue();
        assertThat(message.isShownAt(END.plusSeconds(1))).isFalse();
        assertThat(message(START, END, SystemInformationStatus.ARCHIVED).isShownAt(START)).isFalse();
    }

    @Test
    void aMissingStartShowsAtOnceAndAMissingEndUntilDeleted() {
        var open = message(null, null, SystemInformationStatus.CURRENT);

        assertThat(open.isShownAt(OffsetDateTime.parse("2000-01-01T00:00:00Z"))).isTrue();
        assertThat(open.isShownAt(OffsetDateTime.parse("2999-01-01T00:00:00Z"))).isTrue();
    }

    @Test
    void comparesWindowsByInstant() {
        var message = message(START, END, SystemInformationStatus.CURRENT);

        assertThat(message.hasWindow(OffsetDateTime.parse("2026-12-23T23:00:00Z"), END)).isTrue();
        assertThat(message.hasWindow(START.plusSeconds(1), END)).isFalse();
        assertThat(message.hasWindow(START, null)).isFalse();
        assertThat(message.hasWindow(null, END)).isFalse();
        assertThat(message(null, null, SystemInformationStatus.CURRENT).hasWindow(null, null)).isTrue();
    }

    @Test
    void choosesTheRequestedLanguageThenTheDefaultLanguage() {
        var message = message(null, null, SystemInformationStatus.CURRENT);

        assertThat(message.textFor("de", "en")).contains("Wartung");
        assertThat(message.textFor("fr", "en")).contains("Maintenance");
        assertThat(message.textFor(null, "en")).contains("Maintenance");
        assertThat(message.languageFor("fr", "en")).contains("en");
        assertThat(message.textFor("fr", "es")).isEmpty();
    }

    @Test
    void equalityIsTheId() {
        var other = message(null, null, SystemInformationStatus.ARCHIVED).toBuilder().texts(new HashMap<>()).build();

        assertThat(other).isEqualTo(message(START, END, SystemInformationStatus.CURRENT));
        assertThat(other).hasSameHashCodeAs(message(START, END, SystemInformationStatus.CURRENT));
        assertThat(other.toString()).contains(id.toString());
    }
}
