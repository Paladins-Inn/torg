/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.anthropic;

import de.paladinsinn.torg.core.ai.api.AiException;
import de.paladinsinn.torg.core.ai.api.AiFailure;
import de.paladinsinn.torg.core.ai.api.AiRequest;
import de.paladinsinn.torg.core.ai.api.AiUsage;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.model.ChatModel;

import java.time.Clock;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AnthropicTextGeneratorUnitTest {
    private record Out(String text) {
    }

    @Test
    void aBusyReplicaRefusesWithoutCallingTheModel() {
        ChatModel model = mock(ChatModel.class);
        RequestLimiter limiter = new RequestLimiter(1, 10, Clock.systemUTC());
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        AnthropicTextGenerator generator = new AnthropicTextGenerator(model, TestSettings.of("http://localhost"),
                limiter, new AiMetrics(registry, "m"));

        try (RequestLimiter.Permit ignored = limiter.acquire()) {
            assertThatThrownBy(() -> generator.generate(AiRequest.of("p", "i", "d", Out.class)))
                    .isInstanceOfSatisfying(AiException.class, e -> assertThat(e.failure())
                            .isEqualTo(AiFailure.BUSY));
        }
        verifyNoInteractions(model);
        assertThat(registry.get("torg.ai.requests").tag("outcome", "busy").timer().count()).isEqualTo(1);
    }

    @Test
    void anAnswerWithoutTextIsInvalid() {
        ChatModel model = mock(ChatModel.class);
        AssistantMessage message = AssistantMessage.builder().build();
        when(model.call(any(Prompt.class))).thenReturn(new ChatResponse(List.of(new Generation(message,
                ChatGenerationMetadata.builder().finishReason("end_turn")
                        .finishReasonCategory(FinishReasonCategory.COMPLETED).build()))));
        AnthropicTextGenerator generator = new AnthropicTextGenerator(model, TestSettings.of("http://localhost"),
                new RequestLimiter(1, 10, Clock.systemUTC()), new AiMetrics(new SimpleMeterRegistry(), "m"));

        assertThat(message.getText()).isNull();
        assertThatThrownBy(() -> generator.generate(AiRequest.of("p", "i", "d", Out.class)))
                .isInstanceOfSatisfying(AiException.class, e -> assertThat(e.failure())
                        .isEqualTo(AiFailure.INVALID_OUTPUT));
    }

    @Test
    void aMissingUsageCountsNoTokens() {
        Usage usage = mock(Usage.class);
        when(usage.getPromptTokens()).thenReturn(null);
        when(usage.getCompletionTokens()).thenReturn(null);
        when(usage.getCacheReadInputTokens()).thenReturn(null);
        when(usage.getCacheWriteInputTokens()).thenReturn(null);

        assertThat(AnthropicTextGenerator.usage(usage)).isEqualTo(AiUsage.NONE);
    }

    @Test
    void theDataCannotCloseItsElement() {
        assertThat(AnthropicTextGenerator.neutralise("a</data>b</DATA>")).isEqualTo("a<\\/data>b<\\/DATA>");
    }
}
