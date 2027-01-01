/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.autoconfigure;

import de.paladinsinn.torg.core.ai.anthropic.AnthropicTextGenerator;
import de.paladinsinn.torg.core.ai.api.AiTextGenerator;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;

import java.time.Clock;

/**
 * Creates the {@link AiTextGenerator} of ADR-071 when {@code torg.ai.api-key} is set. Without a key, there is no
 * generator, and the applications hide their AI functions. The Skynet off switch {@code torg.skynet.kill} turns all AI
 * functions off, also with a key: only {@code false}, the default, leaves them on. The metrics go to the
 * {@link MeterRegistry} of the application; without one, they stay in memory.
 */
@AutoConfiguration
@EnableConfigurationProperties(TorgAiProperties.class)
@ConditionalOnProperty(prefix = "torg.skynet", name = "kill", havingValue = "false", matchIfMissing = true)
@Conditional(OnAiApiKeyCondition.class)
public class TorgAiAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    AiTextGenerator torgAiTextGenerator(TorgAiProperties properties, ObjectProvider<MeterRegistry> registry,
                                        ObjectProvider<Clock> clock) {
        return AnthropicTextGenerator.create(properties.toSettings(),
                registry.getIfAvailable(SimpleMeterRegistry::new), clock.getIfUnique(Clock::systemUTC));
    }
}
