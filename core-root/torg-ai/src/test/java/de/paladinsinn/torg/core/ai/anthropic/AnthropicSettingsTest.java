/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.anthropic;

import de.paladinsinn.torg.core.ai.api.AiEffort;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AnthropicSettingsTest {
    private static final Duration T = Duration.ofSeconds(1);

    @Test
    void theSettingsPrintNoKey() {
        assertThat(TestSettings.of("http://localhost").toString())
                .doesNotContain(TestSettings.KEY).contains("model=claude-opus-5-5", "maxRequestsPerHour=60");
    }

    @Test
    void theSettingsCheckTheirTexts() {
        assertThatThrownBy(() -> new AnthropicSettings(null, "u", "m", AiEffort.LOW, 1, T, 0, 1, 1, 1))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AnthropicSettings(" ", "u", "m", AiEffort.LOW, 1, T, 0, 1, 1, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnthropicSettings("k", " ", "m", AiEffort.LOW, 1, T, 0, 1, 1, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnthropicSettings("k", "u", " ", AiEffort.LOW, 1, T, 0, 1, 1, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnthropicSettings("k", "u", "m", null, 1, T, 0, 1, 1, 1))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AnthropicSettings("k", "u", "m", AiEffort.LOW, 1, null, 0, 1, 1, 1))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void theSettingsCheckTheirLimits() {
        assertThatThrownBy(() -> new AnthropicSettings("k", "u", "m", AiEffort.LOW, 1, Duration.ZERO, 0, 1, 1, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnthropicSettings("k", "u", "m", AiEffort.LOW, 1, T.negated(), 0, 1, 1, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnthropicSettings("k", "u", "m", AiEffort.LOW, 1, T, -1, 1, 1, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnthropicSettings("k", "u", "m", AiEffort.LOW, 0, T, 0, 1, 1, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnthropicSettings("k", "u", "m", AiEffort.LOW, 1, T, 0, 0, 1, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnthropicSettings("k", "u", "m", AiEffort.LOW, 1, T, 0, 1, 0, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnthropicSettings("k", "u", "m", AiEffort.LOW, 1, T, 0, 1, 1, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
