/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.anthropic;

import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import de.paladinsinn.torg.core.ai.api.AiFailure;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.SocketTimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FailureClassifierTest {
    @ParameterizedTest
    @CsvSource({"408,TIMEOUT", "504,TIMEOUT", "429,RATE_LIMITED", "500,UNAVAILABLE", "529,UNAVAILABLE",
            "401,REJECTED", "400,REJECTED"})
    void theStatusOfTheProviderDecides(int status, AiFailure expected) {
        AnthropicServiceException error = mock(AnthropicServiceException.class);
        when(error.statusCode()).thenReturn(status);

        assertThat(FailureClassifier.classify(new IllegalStateException("wrapped", error))).isEqualTo(expected);
    }

    @Test
    void aTimeoutOfTheConnectionIsATimeout() {
        assertThat(FailureClassifier.classify(new AnthropicIoException("x", new InterruptedIOException("timeout"))))
                .isEqualTo(AiFailure.TIMEOUT);
        assertThat(FailureClassifier.classify(new AnthropicIoException("x", new SocketTimeoutException("read"))))
                .isEqualTo(AiFailure.TIMEOUT);
    }

    @Test
    void everyOtherErrorMakesTheProviderUnavailable() {
        assertThat(FailureClassifier.classify(new AnthropicIoException("x", new IOException("reset"))))
                .isEqualTo(AiFailure.UNAVAILABLE);
        assertThat(FailureClassifier.classify(new IllegalStateException())).isEqualTo(AiFailure.UNAVAILABLE);
    }
}
