/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.autoconfigure;

import de.paladinsinn.torg.core.ai.anthropic.AnthropicSettings;
import de.paladinsinn.torg.core.ai.anthropic.AnthropicTextGenerator;
import de.paladinsinn.torg.core.ai.api.AiEffort;
import de.paladinsinn.torg.core.ai.api.AiException;
import de.paladinsinn.torg.core.ai.api.AiFailure;
import de.paladinsinn.torg.core.ai.api.AiTextGenerator;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.Clock;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/** The auto-configuration of ADR-071: no generator without a key. */
class TorgAiAutoConfigurationTest {
    private static final String KEY = "torg.ai.api-key=sk-ant-test-synthetic";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgAiAutoConfiguration.class));

    @Test
    void withoutAKeyThereIsNoGenerator() {
        runner.run(context -> assertThat(context).doesNotHaveBean(AiTextGenerator.class));
        runner.withPropertyValues("torg.ai.api-key=")
                .run(context -> assertThat(context).doesNotHaveBean(AiTextGenerator.class));
        runner.withPropertyValues("torg.ai.api-key=  ")
                .run(context -> assertThat(context).doesNotHaveBean(AiTextGenerator.class));
    }

    /** The Skynet off switch turns off all AI functions, also with a key (ADR-071). */
    @Test
    void theKillSwitchTurnsTheAiOffEvenWithAKey() {
        runner.withPropertyValues(KEY, "torg.skynet.kill=true")
                .run(context -> assertThat(context).doesNotHaveBean(AiTextGenerator.class));
        // Only false leaves the AI on, so a typing error never defeats the switch.
        runner.withPropertyValues(KEY, "torg.skynet.kill=ture")
                .run(context -> assertThat(context).doesNotHaveBean(AiTextGenerator.class));
        runner.withPropertyValues(KEY, "torg.skynet.kill=false")
                .run(context -> assertThat(context).hasSingleBean(AiTextGenerator.class));
    }

    @Test
    void aKeyCreatesTheAnthropicGeneratorWithTheDefaults() {
        runner.withPropertyValues(KEY).run(context -> {
            assertThat(context).hasSingleBean(AiTextGenerator.class);
            assertThat(context.getBean(AiTextGenerator.class)).isInstanceOf(AnthropicTextGenerator.class);
            AnthropicSettings settings = context.getBean(TorgAiProperties.class).toSettings();
            assertThat(settings).isEqualTo(new AnthropicSettings("sk-ant-test-synthetic",
                    "https://api.anthropic.com", "claude-opus-5-5", AiEffort.MEDIUM, 16000, Duration.ofSeconds(120),
                    1, 100_000, 2, 60));
        });
    }

    @Test
    void thePropertiesBindAndPrintNoKey() {
        runner.withPropertyValues(KEY, "torg.ai.base-url=http://localhost:1", "torg.ai.model=claude-sonnet-5",
                "torg.ai.effort=high", "torg.ai.max-output-tokens=900", "torg.ai.timeout=PT5S",
                "torg.ai.max-retries=0", "torg.ai.max-input-characters=1000", "torg.ai.max-concurrent=1",
                "torg.ai.max-requests-per-hour=5").run(context -> {
                    TorgAiProperties properties = context.getBean(TorgAiProperties.class);
                    assertThat(properties.toSettings()).isEqualTo(new AnthropicSettings("sk-ant-test-synthetic",
                            "http://localhost:1", "claude-sonnet-5", AiEffort.HIGH, 900, Duration.ofSeconds(5), 0,
                            1000, 1, 5));
                    assertThat(properties.toString()).doesNotContain("sk-ant").contains("apiKey=***");
                });
        assertThat(new TorgAiProperties("", "u", "m", AiEffort.LOW, 1, Duration.ofSeconds(1), 0, 1, 1, 1)
                .toString()).contains("apiKey=,");
    }

    @Test
    void theGeneratorUsesTheRegistryAndTheClockOfTheApplication() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        runner.withPropertyValues(KEY, "torg.ai.max-input-characters=1")
                .withBean(MeterRegistry.class, () -> registry)
                .withBean(Clock.class, Clock::systemUTC)
                .run(context -> {
                    AiTextGenerator generator = context.getBean(AiTextGenerator.class);
                    try {
                        generator.generate(de.paladinsinn.torg.core.ai.api.AiRequest.of("p", "ii", "", String.class));
                    } catch (AiException e) {
                        assertThat(e.failure()).isEqualTo(AiFailure.INPUT_TOO_LARGE);
                    }
                    assertThat(registry.get("torg.ai.requests").tag("outcome", "input-too-large").timer().count())
                            .isEqualTo(1);
                });
    }

    @Test
    void anOwnGeneratorOfTheApplicationWins() {
        AiTextGenerator own = new AiTextGenerator() {
            @Override
            public <T> de.paladinsinn.torg.core.ai.api.AiResult<T> generate(
                    de.paladinsinn.torg.core.ai.api.AiRequest<T> request) {
                throw new AiException(AiFailure.BUSY);
            }
        };
        runner.withPropertyValues(KEY).withBean(AiTextGenerator.class, () -> own)
                .run(context -> assertThat(context.getBean(AiTextGenerator.class)).isSameAs(own));
    }
}
