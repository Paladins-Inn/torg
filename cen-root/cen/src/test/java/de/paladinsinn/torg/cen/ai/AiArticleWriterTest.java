/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.ai;

import de.paladinsinn.torg.cen.application.port.out.ArticleWriterException;
import de.paladinsinn.torg.cen.application.port.out.ArticleWriterPort;
import de.paladinsinn.torg.cen.domain.ArticleField;
import de.paladinsinn.torg.core.ai.api.AiException;
import de.paladinsinn.torg.core.ai.api.AiFailure;
import de.paladinsinn.torg.core.ai.api.AiRequest;
import de.paladinsinn.torg.core.ai.api.AiResult;
import de.paladinsinn.torg.core.ai.api.AiTextGenerator;
import de.paladinsinn.torg.core.ai.api.AiUsage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The adapter of the AI service (ADR-071): the purposes and the instructions of the requests, the data as data, the output
 * types, and the failures without content.
 */
class AiArticleWriterTest {
    private final List<AiRequest<?>> requests = new ArrayList<>();

    private AiArticleWriter writer(final AiTextGenerator generator) {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        if (generator != null) {
            beans.addBean("generator", generator);
        }
        return new AiArticleWriter(beans.getBeanProvider(AiTextGenerator.class));
    }

    private AiTextGenerator answering(final Object value) {
        return new AiTextGenerator() {
            @Override
            public <T> AiResult<T> generate(final AiRequest<T> request) {
                requests.add(request);
                return new AiResult<>(request.outputType().cast(value), AiUsage.NONE, "claude-opus-5-5");
            }
        };
    }

    @Test
    void aFormulationSendsTheDataWithTheInstructionsOfCen() {
        AiArticleWriter writer = writer(answering(new AiArticleWriter.FormulatedArticle("T", "Te", "Tx")));

        assertThat(writer.isAvailable()).isTrue();
        assertThat(writer.formulate("SYN data")).isEqualTo(new ArticleWriterPort.WrittenArticle("T", "Te", "Tx"));
        AiRequest<?> request = requests.getFirst();
        assertThat(request.purpose()).isEqualTo("cen-formulate");
        assertThat(request.data()).isEqualTo("SYN data");
        assertThat(request.instructions()).isEqualTo(AiArticleWriter.FORMULATION).contains("{{op1}}");
        assertThat(request.outputType()).isEqualTo(AiArticleWriter.FormulatedArticle.class);
    }

    @Test
    void aTranslationNamesTheLanguagesAndTheField() {
        AiArticleWriter writer = writer(answering(new AiArticleWriter.TranslatedText("SYN Titel")));

        assertThat(writer.translate(ArticleField.TITLE_IMAGE_ALT, "en", "de", "SYN")).isEqualTo("SYN Titel");
        AiRequest<?> request = requests.getFirst();
        assertThat(request.purpose()).isEqualTo("cen-translate");
        assertThat(request.instructions()).contains("from British English into German",
                "the title image alt of a news article, written in plain text", "at most 250 characters");
        assertThat(AiArticleWriter.translation(ArticleField.TEXT, "fr", "es")).contains(
                "from French into Spanish (Spain)", "written in Markdown");
    }

    @Test
    void aFailureNamesItsReasonOnly() {
        AiArticleWriter failing = writer(new AiTextGenerator() {
            @Override
            public <T> AiResult<T> generate(final AiRequest<T> request) {
                throw new AiException(AiFailure.RATE_LIMITED);
            }
        });
        assertThatThrownBy(() -> failing.formulate("SYN secret")).isInstanceOf(ArticleWriterException.class)
                .hasMessage("AI writer failed: rate-limited").extracting("reason").isEqualTo("rate-limited");

        AiArticleWriter missing = writer(null);
        assertThat(missing.isAvailable()).isFalse();
        assertThatThrownBy(() -> missing.translate(ArticleField.TEXT, "en", "de", "SYN"))
                .isInstanceOf(ArticleWriterException.class).extracting("reason").isEqualTo("unavailable");
    }
}
