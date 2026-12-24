/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.systeminformation;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SystemInformationPolicyTest {
    private static final OffsetDateTime START = OffsetDateTime.parse("2026-12-24T00:00:00Z");
    private final SystemInformationPolicy policy = new SystemInformationPolicy(List.of("en-GB", "de", "fr", "es-ES"),
            "en", 20);

    @Test
    void normalisesTheLanguagesWithTheDefaultFirst() {
        var other = new SystemInformationPolicy(List.of("de", "fr"), "en_GB", 5);

        assertThat(policy.getLanguages()).containsExactly("en", "de", "fr", "es");
        assertThat(policy.getDefaultLanguage()).isEqualTo("en");
        assertThat(policy.getMaxLength()).isEqualTo(20);
        assertThat(other.getLanguages()).containsExactly("en", "de", "fr");
        assertThat(SystemInformationPolicy.language(" DE ")).isEqualTo("de");
    }

    @Test
    void rejectsAMissingDefaultLanguageAndANonPositiveLength() {
        assertThatThrownBy(() -> new SystemInformationPolicy(List.of(), null, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SystemInformationPolicy(List.of(), " ", 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SystemInformationPolicy(List.of(), "en", 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(SystemInformationPolicy.DEFAULT_MAX_LENGTH).isEqualTo(5000);
    }

    @Test
    void normaliseDropsBlankTextsAndOrdersByTheConfiguredLanguages() {
        var texts = new LinkedHashMap<String, String>();
        texts.put("xx", "Unknown");
        texts.put("DE", "  Wartung \n");
        texts.put("fr", "   ");
        texts.put("es", null);
        texts.put(" ", "No language");
        texts.put(null, "No key");
        texts.put("en-GB", "Maintenance");

        assertThat(policy.normalise(texts)).containsExactly(Map.entry("en", "Maintenance"),
                Map.entry("de", "Wartung"), Map.entry("xx", "Unknown"));
        assertThat(policy.normalise(null)).isEmpty();
    }

    @Test
    void acceptsAValidMessage() {
        assertThat(policy.violations(Map.of("en", "Maintenance"), START, START.plusDays(1))).isEmpty();
        assertThat(policy.violations(Map.of("en", "Maintenance"), null, null)).isEmpty();
        assertThat(policy.violations(Map.of("en", "Maintenance"), START, null)).isEmpty();
        assertThat(policy.violations(Map.of("en", "Maintenance"), null, START)).isEmpty();
    }

    @Test
    void requiresTheTextInTheDefaultLanguage() {
        assertThat(policy.violations(Map.of("de", "Wartung"), null, null))
                .containsExactly(new SystemInformationViolation("texts.en", SystemInformationViolation.REQUIRED,
                        "The text in the default language is required."));
    }

    @Test
    void rejectsUnknownLanguagesAndTooLongTexts() {
        var texts = new HashMap<String, String>();
        texts.put("en", "Maintenance");
        texts.put("de", "Wartung, Wartung, Wartung");
        texts.put("xx", "x");

        assertThat(policy.violations(texts, null, null))
                .extracting(SystemInformationViolation::field, SystemInformationViolation::code)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("texts.de", SystemInformationViolation.LENGTH),
                        org.assertj.core.groups.Tuple.tuple("texts.xx", SystemInformationViolation.UNKNOWN_LANGUAGE));
    }

    @Test
    void requiresTheEndAfterTheStart() {
        assertThat(policy.violations(Map.of("en", "Maintenance"), START, START))
                .extracting(SystemInformationViolation::field, SystemInformationViolation::code)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("end", SystemInformationViolation.PERIOD));
        assertThat(policy.violations(Map.of("en", "Maintenance"), START, START.minusSeconds(1))).hasSize(1);
    }
}
