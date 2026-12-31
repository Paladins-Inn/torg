/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events.cloud;

import de.paladinsinn.torg.cen.application.port.out.ArticleKey;
import de.paladinsinn.torg.cen.application.port.out.PublishedArticle;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.domain.event.ArticleChanged;
import de.paladinsinn.torg.cen.domain.event.ArticlesDeleted;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.EventSender;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeScanner;
import de.paladinsinn.torg.core.events.registry.EventTypeDescriptor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * The events {@code cen.article.<event>} (ADR-003, ADR-065): their types and routing keys, their data as a reader sees
 * the article with absolute addresses, the sending after the commit, and no {@code released} or {@code updated} without
 * the public base URL.
 */
class ArticleCloudEventsTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final UUID ARTICLE = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    private static final UUID MISSION = UUID.fromString("00000000-0000-4000-8000-0000000000b1");
    private static final UUID IMAGE = UUID.fromString("00000000-0000-4000-8000-0000000000c1");
    private static final Instant RELEASED = Instant.parse("2026-12-27T10:15:30Z");
    private static final Instant HAPPENED = Instant.parse("2026-12-20T18:00:00Z");
    private static final LocalDate CED = LocalDate.of(2018, 3, 5);
    private static final SourceRef SOURCE = new SourceRef(SourceKind.MISSION, MISSION);
    private static final ArticleVariant DE = new ArticleVariant("de", "SYN Titel", "SYN Anriss", "SYN Text", "SYN Bild");
    private static final ArticleVariant EN = new ArticleVariant("en", "SYN Title", "SYN teaser", "SYN text ![x](image:"
            + IMAGE + ")");
    private static final PublishedArticle PUBLISHED = new PublishedArticle(ARTICLE, 4, "synthetic-faction", SOURCE, CED,
            HAPPENED, RELEASED, IMAGE, List.of(IMAGE), List.of(DE, EN));
    private static final ArticleKey KEY = new ArticleKey(ARTICLE, 5, "synthetic-faction", SOURCE);

    private final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
    private final List<Object> sent = new ArrayList<>();
    private final EventSender sender = sent::add;

    @AfterEach
    void clearTransaction() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private ArticleCloudEvents events(final String baseUrl) {
        return new ArticleCloudEvents(publisher, sender, baseUrl, "page-lang");
    }

    @Test
    void theRegistryKnowsTheFourEventsOfTheArticles() {
        CloudEventTypeRegistry registry = new CloudEventTypeRegistry(CloudEventTypeScanner.scan(
                List.of(ArticleCloudEvents.class.getPackageName()), getClass().getClassLoader()));

        assertThat(registry.all()).extracting(EventTypeDescriptor::javaType, EventTypeDescriptor::type,
                EventTypeDescriptor::routingKey).containsExactlyInAnyOrder(
                org.assertj.core.groups.Tuple.tuple(ArticleDeletedV1.class,
                        "de.paladinsinn.torg.cen.article.deleted.v1", "cen.article.deleted"),
                org.assertj.core.groups.Tuple.tuple(ArticleReleasedV1.class,
                        "de.paladinsinn.torg.cen.article.released.v1", "cen.article.released"),
                org.assertj.core.groups.Tuple.tuple(ArticleUpdatedV1.class,
                        "de.paladinsinn.torg.cen.article.updated.v1", "cen.article.updated"),
                org.assertj.core.groups.Tuple.tuple(ArticleWithdrawnV1.class,
                        "de.paladinsinn.torg.cen.article.withdrawn.v1", "cen.article.withdrawn"));
    }

    @Test
    void theEventsOfTheEditorPagesStayLocal() {
        ArticleCloudEvents events = events("https://news.example.org");
        ArticleChanged changed = new ArticleChanged(ARTICLE, ArticleChanged.Change.SAVED);
        ArticlesDeleted deleted = new ArticlesDeleted(2);

        events.publish(changed);
        events.publish(deleted);

        verify(publisher).publishEvent(changed);
        verify(publisher).publishEvent(deleted);
        assertThat(sent).isEmpty();
    }

    @Test
    void aReleaseCarriesTheArticleAsAReaderSeesItWithAbsoluteAddresses() {
        events("https://news.example.org//").released(PUBLISHED);

        String page = "https://news.example.org/news/" + ARTICLE;
        ArticleData expected = new ArticleData(ARTICLE, 4, "synthetic-faction", SourceKind.MISSION, MISSION, CED,
                OffsetDateTime.of(2026, 12, 20, 18, 0, 0, 0, ZoneOffset.UTC),
                OffsetDateTime.of(2026, 12, 27, 10, 15, 30, 0, ZoneOffset.UTC), page, IMAGE,
                List.of(new ArticleData.ImageData(IMAGE, "https://news.example.org/images/" + IMAGE)),
                List.of(new ArticleData.VariantData("de", "SYN Titel", "SYN Anriss", "SYN Text", "SYN Bild",
                                page + "?page-lang=de"),
                        new ArticleData.VariantData("en", "SYN Title", "SYN teaser", EN.text(), "",
                                page + "?page-lang=en")));
        assertThat(sent).containsExactly(new ArticleReleasedV1(expected));
        assertThat(((CloudEventSubject) sent.getFirst()).cloudEventSubject()).isEqualTo(ARTICLE.toString());
    }

    @Test
    void theDataIsWrittenAsTheFieldsOfTheCatalogueAndNothingElse() {
        ArticleCloudEvents events = events("https://news.example.org");
        events.updated(PUBLISHED);
        events.withdrawn(KEY);

        JsonNode updated = JSON.valueToTree(sent.get(0));
        assertThat(sent.get(0)).isInstanceOfSatisfying(ArticleUpdatedV1.class,
                event -> assertThat(event.cloudEventSubject()).isEqualTo(ARTICLE.toString()));
        assertThat(names(updated)).containsExactlyInAnyOrder("id", "version", "faction", "kind", "source", "ced",
                "happened", "released", "url", "titleImage", "images", "variants", "aiLabelHidden", "authors");
        assertThat(updated.get("kind").asString()).isEqualTo("MISSION");
        assertThat(updated.get("ced").asString()).isEqualTo("2018-03-05");
        assertThat(names(updated.get("variants").get(0))).containsExactlyInAnyOrder("language", "title", "teaser",
                "text", "titleImageAlt", "url", "aiAssisted");
        assertThat(names(updated.get("images").get(0))).containsExactlyInAnyOrder("id", "url");

        JsonNode withdrawn = JSON.valueToTree(sent.get(1));
        assertThat(names(withdrawn)).containsExactlyInAnyOrder("id", "version", "faction", "kind", "source");
        assertThat(withdrawn.get("version").asInt()).isEqualTo(5);
    }

    private static Set<String> names(final JsonNode node) {
        return Set.copyOf(node.propertyNames());
    }

    @Test
    void theDataCarriesTheAuthorsAndTheAiLabel() {
        events("https://news.example.org").released(new PublishedArticle(ARTICLE, 4, "synthetic-faction", SOURCE, null,
                null, RELEASED, null, List.of(), List.of(new ArticleVariant("de", "SYN", "SYN", "SYN", "", true), EN),
                true, List.of("SYN First", "SYN Second")));

        assertThat(sent).singleElement().isInstanceOfSatisfying(ArticleReleasedV1.class, event -> {
            assertThat(event.data().aiLabelHidden()).isTrue();
            assertThat(event.data().authors()).containsExactly("SYN First", "SYN Second");
            assertThat(event.data().variants()).extracting(ArticleData.VariantData::aiAssisted)
                    .containsExactly(true, false);
        });
        assertThat(new ArticleData(ARTICLE, 4, "synthetic-faction", SourceKind.MISSION, MISSION, null, null, null,
                "x", null, List.of(), List.of(), false, null).authors()).isEmpty();
    }

    @Test
    void anArticleWithoutTheDatesOfItsSourceHasNoDates() {
        events("https://news.example.org").updated(new PublishedArticle(ARTICLE, 4, "synthetic-faction", SOURCE, null,
                null, RELEASED, null, List.of(), List.of(EN)));

        assertThat(sent).singleElement().isInstanceOfSatisfying(ArticleUpdatedV1.class, event -> {
            assertThat(event.data().ced()).isNull();
            assertThat(event.data().happened()).isNull();
            assertThat(event.data().titleImage()).isNull();
            assertThat(event.data().images()).isEmpty();
        });
    }

    @Test
    void aWithdrawalAndADeletionCarryOnlyTheIdentifiers() {
        ArticleCloudEvents events = events("https://news.example.org");

        events.withdrawn(KEY);
        events.deleted(KEY);

        ArticleKeyData data = new ArticleKeyData(ARTICLE, 5, "synthetic-faction", SourceKind.MISSION, MISSION);
        assertThat(sent).containsExactly(new ArticleWithdrawnV1(data), new ArticleDeletedV1(data));
        assertThat(sent).allSatisfy(event ->
                assertThat(((CloudEventSubject) event).cloudEventSubject()).isEqualTo(ARTICLE.toString()));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "/"})
    void withoutThePublicBaseUrlOnlyTheIdentifiersAreSent(final String baseUrl) {
        ArticleCloudEvents events = events(baseUrl);

        events.released(PUBLISHED);
        events.updated(PUBLISHED);
        events.deleted(KEY);

        assertThat(sent).containsExactly(new ArticleDeletedV1(new ArticleKeyData(ARTICLE, 5, "synthetic-faction",
                SourceKind.MISSION, MISSION)));
        verifyNoInteractions(publisher);
    }

    @Test
    void insideATransactionTheEventsWaitForTheCommit() {
        TransactionSynchronizationManager.initSynchronization();
        ArticleCloudEvents events = events("https://news.example.org");

        events.released(PUBLISHED);
        events.withdrawn(KEY);

        assertThat(sent).isEmpty();
        List<TransactionSynchronization> synchronizations = TransactionSynchronizationManager.getSynchronizations();
        synchronizations.forEach(TransactionSynchronization::afterCommit);
        assertThat(sent).hasSize(2).first().isInstanceOf(ArticleReleasedV1.class);
        assertThat(sent.get(1)).isInstanceOf(ArticleWithdrawnV1.class);
    }
}
