/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.api;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The framework-free API of ADR-071. */
class ApiModelTest {
    private record Out(String text) {
    }

    @Test
    void aRequestKeepsItsPartsAndDefaultsToTheConfiguration() {
        AiRequest<Out> request = AiRequest.of("cen-formulate", "Write.", "data", Out.class);

        assertThat(request.purpose()).isEqualTo("cen-formulate");
        assertThat(request.effort()).isNull();
        assertThat(request.maxOutputTokens()).isNull();
        assertThat(request.inputCharacters()).isEqualTo(10);

        AiRequest<Out> tuned = request.withEffort(AiEffort.HIGH).withMaxOutputTokens(500);
        assertThat(tuned.effort()).isEqualTo(AiEffort.HIGH);
        assertThat(tuned.maxOutputTokens()).isEqualTo(500);
        assertThat(tuned.instructions()).isEqualTo("Write.");
    }

    @Test
    void aRequestPrintsNoContent() {
        AiRequest<Out> request = AiRequest.of("p", "secret instructions", "secret data", Out.class);

        assertThat(request.toString()).doesNotContain("secret").contains("purpose=p", "inputCharacters=30");
    }

    @Test
    void aRequestChecksItsParts() {
        assertThatThrownBy(() -> AiRequest.of(null, "i", "d", Out.class)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> AiRequest.of("p", null, "d", Out.class)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> AiRequest.of("p", "i", null, Out.class)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> AiRequest.of("p", "i", "d", null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> AiRequest.of("Bad Purpose", "i", "d", Out.class))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AiRequest.of("p".repeat(41), "i", "d", Out.class))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AiRequest.of("p", " ", "d", Out.class))
                .isInstanceOf(IllegalArgumentException.class);
        AiRequest<Out> request = AiRequest.of("p", "i", "", Out.class);
        assertThatThrownBy(() -> request.withMaxOutputTokens(0)).isInstanceOf(IllegalArgumentException.class);
        assertThat(request.withMaxOutputTokens(1).maxOutputTokens()).isEqualTo(1);
    }

    @Test
    void aResultNeedsAllPartsAndPrintsNoValue() {
        AiResult<Out> result = new AiResult<>(new Out("secret answer"), AiUsage.NONE, "m");

        assertThat(result.toString()).doesNotContain("secret").contains("Out", "model=m");
        assertThatThrownBy(() -> new AiResult<>(null, AiUsage.NONE, "m")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AiResult<>(new Out("x"), null, "m")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AiResult<>(new Out("x"), AiUsage.NONE, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void theUsageRefusesNegativeCounts() {
        assertThat(new AiUsage(1, 2, 3, 4).cacheWriteTokens()).isEqualTo(4);
        assertThatThrownBy(() -> new AiUsage(-1, 0, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AiUsage(0, -1, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AiUsage(0, 0, -1, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AiUsage(0, 0, 0, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theExceptionNamesTheFailureOnly() {
        IllegalStateException cause = new IllegalStateException("x");

        AiException withCause = new AiException(AiFailure.RATE_LIMITED, cause);
        AiException without = new AiException(AiFailure.HOURLY_LIMIT);

        assertThat(withCause.failure()).isEqualTo(AiFailure.RATE_LIMITED);
        assertThat(withCause).hasMessage("AI request failed: rate-limited").hasCause(cause);
        assertThat(without.getCause()).isNull();
        assertThat(AiFailure.INVALID_OUTPUT.tag()).isEqualTo("invalid-output");
        assertThat(AiEffort.valueOf("XHIGH")).isEqualTo(AiEffort.XHIGH);
    }

    @Test
    void theGeneratorIsAFunctionalInterface() {
        AiTextGenerator generator = new AiTextGenerator() {
            @Override
            public <T> AiResult<T> generate(AiRequest<T> request) {
                throw new AiException(AiFailure.BUSY);
            }
        };

        assertThatThrownBy(() -> generator.generate(AiRequest.of("p", "i", "d", Out.class)))
                .isInstanceOf(AiException.class);
    }
}
