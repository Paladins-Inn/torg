/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data;

import java.time.LocalDate;
import de.paladinsinn.torg.cen.domain.Campaign;
import de.paladinsinn.torg.cen.application.port.out.CampaignPersistencePort;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleFilter;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The persistence adapters of Core Earth News against PostgreSQL with the schema of {@code cen-data-schema} (ADR-065):
 * Hibernate validates the mapping ({@code ddl-auto=validate}), the source copies and the articles round-trip, the
 * search skips deleted objects, and the retention deletes only source copies without article. The data is generated
 * in the test.
 */
@SpringBootTest(classes = {CenDataTestApplication.class, CenPersistenceIT.Containers.class})
@ActiveProfiles("test")
class CenPersistenceIT {
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");

    @Autowired
    private SourcePersistencePort sources;

    @Autowired
    private ArticlePersistencePort articles;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void cleanUp() {
        jdbc.update("DELETE FROM cen_article");
        jdbc.update("DELETE FROM cen_source");
    }

    private static SourceObject source(final SourceKind kind, final String name) {
        return SourceObject.builder().ref(new SourceRef(kind, UUID.randomUUID())).version(3).name(name)
                .summary("SYN summary").longText("SYN long text").factions(Set.of("delphi-council", "synthetic"))
                .ced(LocalDate.of(2018, 3, 5)).cedAssigned(true).happened(NOW).imageUrl("https://dcis.example.org/images/x").imageId(UUID.randomUUID())
                .outcome("GOOD").xp(5).dcisPublished(true).rated(NOW).created(NOW.minus(1, ChronoUnit.DAYS))
                .modified(NOW).build();
    }

    @Test
    void sourceCopiesRoundTripAndAreReplaced() {
        SourceObject source = source(SourceKind.MISSION, "SYN Mission");
        sources.save(new SourceRecord(source, NOW));

        assertThat(sources.find(source.ref())).get().satisfies(record -> {
            assertThat(record.source()).isEqualTo(source);
            assertThat(record.received()).isEqualTo(NOW);
        });
        assertThat(jdbc.queryForObject("SELECT fingerprint FROM cen_source", String.class))
                .isEqualTo(source.fingerprint());

        SourceObject changed = source.toBuilder().version(4).name("SYN Renamed").factions(Set.of("other"))
                .deleted(NOW).build();
        sources.save(new SourceRecord(changed, NOW.plusSeconds(5)));
        assertThat(sources.find(source.ref())).get().extracting(SourceRecord::source).isEqualTo(changed);
        assertThat(sources.find(new SourceRef(SourceKind.REPORT, source.ref().id()))).isEmpty();
    }

    @Test
    void theSearchReturnsOnlyLinkableObjectsAndFindAllLoadsByKey() {
        Set<String> other = Set.of("other");
        SourceObject point = source(SourceKind.DECISION_POINT, "SYN A Point").toBuilder().factions(other)
                .rated(null).build();
        SourceObject ownReport = source(SourceKind.REPORT, "SYN B Own Report");
        SourceObject foreignReport = source(SourceKind.REPORT, "SYN C Foreign Report").toBuilder().factions(other)
                .build();
        SourceObject publishedMission = source(SourceKind.MISSION, "SYN D Published Mission").toBuilder()
                .factions(other).build();
        SourceObject hiddenMission = publishedMission.toBuilder().ref(new SourceRef(SourceKind.MISSION,
                UUID.randomUUID())).name("SYN E Hidden Mission").dcisPublished(false).build();
        SourceObject pastNote = source(SourceKind.NOTE_TO_OPERATIVES, "SYN F Past Note").toBuilder().factions(other)
                .happened(NOW.minus(1, ChronoUnit.DAYS)).build();
        SourceObject futureNote = pastNote.toBuilder().ref(new SourceRef(SourceKind.NOTE_TO_OPERATIVES,
                UUID.randomUUID())).name("SYN G Future Note").happened(NOW.plus(1, ChronoUnit.DAYS)).build();
        SourceObject gone = source(SourceKind.REPORT, "SYN H Gone").toBuilder().deleted(NOW).build();
        List<SourceObject> all = List.of(point, ownReport, foreignReport, publishedMission, hiddenMission, pastNote,
                futureNote, gone);
        all.forEach(source -> sources.save(new SourceRecord(source, NOW)));
        List<String> editor = List.of("synthetic");

        List<SourceObject> found = sources.search("syn", editor, NOW, 20);
        // the query applies the rule of the domain, so a limit counts only linkable objects
        assertThat(found).containsExactlyElementsOf(all.stream().filter(source -> source.isLinkableFor(editor, NOW))
                .toList());
        assertThat(found).extracting(SourceObject::name).containsExactly("SYN A Point", "SYN B Own Report",
                "SYN D Published Mission", "SYN F Past Note");
        assertThat(sources.search("foreign", editor, NOW, 20)).isEmpty();
        assertThat(sources.search("foreign", List.of("other"), NOW, 20)).containsExactly(foreignReport);
        assertThat(sources.search("", editor, NOW, 2)).containsExactly(point, ownReport);
        assertThat(sources.findAll(List.of(point.ref(), gone.ref()))).containsExactlyInAnyOrder(point, gone);
        assertThat(sources.findAll(List.of())).isEmpty();
    }

    @Test
    void articlesRoundTripWithVariantsImagesAndVersions() {
        SourceObject source = source(SourceKind.DECISION_POINT, "SYN Point");
        sources.save(new SourceRecord(source, NOW));
        Article draft = Article.draft(UUID.randomUUID(), "delphi-council", source.ref(),
                new ArticleVariant("en", "SYN Title", "SYN teaser", "SYN text"), NOW);

        Article saved = articles.save(draft);
        assertThat(saved.version()).isZero();
        assertThat(saved).isEqualTo(draft);

        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        Article edited = saved.withVariant(new ArticleVariant("de", "SYN Titel", "SYN Anriss", "SYN Text"), NOW)
                .attachImage(second, NOW).attachImage(first, NOW).withTitleImage(first, NOW)
                .noticed(SourceNotice.SOURCE_CHANGED, NOW).release(NOW);
        Article stored = articles.save(edited);

        assertThat(stored.version()).isEqualTo(1);
        assertThat(stored.images()).containsExactly(second, first);
        assertThat(stored.variants()).containsOnlyKeys("en", "de");
        assertThat(stored.toBuilder().version(0).build()).isEqualTo(edited);
        assertThat(articles.findById(draft.id())).contains(stored);
        assertThat(articles.findBySource(source.ref())).containsExactly(stored);
        assertThat(articles.findPage(new ArticleFilter("delphi-council", null, null, false), 1, 10))
                .containsExactly(stored);
        assertThat(articles.findByFactionAndState("delphi-council", ArticleState.RELEASED)).containsExactly(stored);
        assertThat(articles.findByFactionAndState("delphi-council", ArticleState.DRAFT)).isEmpty();
    }

    /** The pages follow the state, the last change, and the id; the counts and every filter apply to all pages. */
    @Test
    void theWorkListIsSortedFilteredCountedAndPagedByTheDatabase() {
        ArticleVariant variant = new ArticleVariant("en", "SYN", "SYN", "SYN");
        List<Article> expected = new ArrayList<>();
        for (ArticleState state : ArticleState.values()) {
            for (int age = 0; age < 3; age++) {
                SourceKind kind = age == 0 ? SourceKind.REPORT : SourceKind.MISSION;
                SourceObject source = source(kind, "SYN " + state + age);
                sources.save(new SourceRecord(source, NOW));
                // two articles of each state changed at the same time, so the id decides
                expected.add(articles.save(Article.draft(new UUID(state.ordinal(), age), "synthetic", source.ref(),
                        variant, NOW.minusSeconds(Math.min(age, 1))).toBuilder().state(state)
                        .notice(age == 2 ? SourceNotice.SOURCE_CHANGED : null).build()));
                articles.save(Article.draft(UUID.randomUUID(), "other", source.ref(), variant, NOW));
            }
        }
        ArticleFilter all = new ArticleFilter("synthetic", null, null, false);

        assertThat(articles.findPage(all, 1, 5)).containsExactlyElementsOf(expected.subList(0, 5));
        assertThat(articles.findPage(all, 2, 5)).containsExactlyElementsOf(expected.subList(5, 10));
        assertThat(articles.findPage(all, 3, 5)).containsExactlyElementsOf(expected.subList(10, 12));
        assertThat(articles.countByState(all)).hasSize(4).allSatisfy((state, count) -> assertThat(count).isEqualTo(3));

        ArticleFilter filtered = new ArticleFilter("synthetic", Set.of(ArticleState.IN_EDIT), SourceKind.MISSION, true);
        assertThat(articles.findPage(filtered, 1, 5)).containsExactly(expected.get(5));
        assertThat(articles.countByState(filtered)).containsExactly(Map.entry(ArticleState.IN_EDIT, 1L));
        ArticleFilter unpublished = new ArticleFilter("synthetic", Set.of(ArticleState.WITHDRAWN, ArticleState.DRAFT,
                ArticleState.IN_EDIT), null, false);
        assertThat(articles.findPage(unpublished, 1, 20)).containsExactlyElementsOf(expected.stream()
                .filter(article -> article.state() != ArticleState.RELEASED).toList());
        assertThat(articles.countByState(unpublished)).hasSize(3).doesNotContainKey(ArticleState.RELEASED);
        assertThat(articles.countByState(new ArticleFilter("synthetic", null, SourceKind.REPORT, true))).isEmpty();
        assertThat(articles.countByState(new ArticleFilter("synthetic", null, SourceKind.REPORT, false))).hasSize(4);
        assertThat(articles.countByState(new ArticleFilter("unknown", null, null, false))).isEmpty();
    }

    @Test
    void theAlternativeTextOfTheTitleImageRoundTripsForEachLanguage() {
        SourceObject source = source(SourceKind.MISSION, "SYN Mission");
        sources.save(new SourceRecord(source, NOW));
        UUID image = UUID.randomUUID();
        Article article = Article.draft(UUID.randomUUID(), "delphi-council", source.ref(),
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW).attachImage(image, NOW)
                .withTitleImage(image, NOW)
                .withVariant(new ArticleVariant("de", "SYN", "SYN", "SYN", "SYN Alternativtext"), NOW);

        articles.save(article);

        assertThat(articles.findById(article.id()).orElseThrow().sortedVariants())
                .extracting(ArticleVariant::titleImageAlt).containsExactly("SYN Alternativtext", "");
    }

    @Test
    void aDeletedVariantLeavesTheDatabase() {
        SourceObject source = source(SourceKind.MISSION, "SYN Mission");
        sources.save(new SourceRecord(source, NOW));
        ArticleVariant german = new ArticleVariant("de", "SYN", "SYN", "SYN");
        Article stored = articles.save(Article.draft(UUID.randomUUID(), "delphi-council", source.ref(),
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW).withVariant(german, NOW));

        Article changed = articles.save(stored.withoutVariant("en", NOW));

        assertThat(changed.version()).isEqualTo(1);
        assertThat(articles.findById(stored.id()).orElseThrow().sortedVariants()).containsExactly(german);
        assertThat(jdbc.queryForList("SELECT language FROM cen_article_variant", String.class))
                .containsExactly("de");
    }

    @Test
    void uneditedDraftsAreFoundAndDeleted() {
        SourceObject source = source(SourceKind.MISSION, "SYN Mission");
        sources.save(new SourceRecord(source, NOW));
        ArticleVariant variant = new ArticleVariant("en", "SYN", "SYN", "SYN");
        Article unedited = articles.save(Article.draft(UUID.randomUUID(), "delphi-council", source.ref(), variant,
                NOW));
        articles.save(Article.draft(UUID.randomUUID(), "synthetic", source.ref(), variant, NOW)
                .withVariant(variant, NOW).toBuilder().state(ArticleState.DRAFT).build());

        assertThat(articles.findUneditedDrafts()).containsExactly(unedited);

        assertThat(articles.delete(unedited.id(), unedited.version())).isTrue();
        assertThat(articles.findById(unedited.id())).isEmpty();
        assertThat(articles.delete(unedited.id(), unedited.version())).isFalse();
    }

    /** Each call runs in a transaction of its own, so only the version of the article tells of the other change. */
    @Test
    void aStaleVersionIsNeitherSavedNorDeleted() {
        SourceObject source = source(SourceKind.MISSION, "SYN Mission");
        sources.save(new SourceRecord(source, NOW));
        ArticleVariant variant = new ArticleVariant("en", "SYN", "SYN", "SYN");
        Article read = articles.save(Article.draft(UUID.randomUUID(), "delphi-council", source.ref(), variant, NOW));
        Article winner = articles.save(read.withVariant(new ArticleVariant("en", "SYN winner", "SYN", "SYN"), NOW));

        assertThatThrownBy(() -> articles.save(read.withVariant(new ArticleVariant("en", "SYN late", "SYN", "SYN"),
                NOW))).isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(articles.delete(read.id(), read.version())).isFalse();

        assertThat(articles.findById(read.id())).contains(winner);
        assertThat(articles.delete(winner.id(), winner.version())).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cen_article_variant", Integer.class)).isZero();
    }

    @Test
    void theRetentionDeletesOnlyOldSourcesWithoutArticles() {
        SourceObject old = source(SourceKind.REPORT, "SYN Old");
        SourceObject fresh = source(SourceKind.REPORT, "SYN Fresh");
        SourceObject withArticle = source(SourceKind.REPORT, "SYN Kept");
        sources.save(new SourceRecord(old, NOW.minus(100, ChronoUnit.DAYS)));
        sources.save(new SourceRecord(fresh, NOW));
        sources.save(new SourceRecord(withArticle, NOW.minus(100, ChronoUnit.DAYS)));
        articles.save(Article.draft(UUID.randomUUID(), "delphi-council", withArticle.ref(),
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));

        assertThat(sources.deleteWithoutArticlesReceivedBefore(NOW.minus(90, ChronoUnit.DAYS))).isEqualTo(1);

        assertThat(sources.find(old.ref())).isEmpty();
        assertThat(sources.find(fresh.ref())).isPresent();
        assertThat(sources.find(withArticle.ref())).isPresent();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cen_source_faction", Integer.class)).isEqualTo(4);
    }

    /** PostgreSQL with the schema {@code cen}; one container for every context of the test JVM. */
    @TestConfiguration(proxyBeanMethods = false)
    static class Containers {
        private static final PostgreSQLContainer POSTGRES =
                new PostgreSQLContainer(DockerImageName.parse("postgres:19-alpine")).withInitScript("cen-schema.sql");

        @Bean(destroyMethod = "")
        @ServiceConnection
        PostgreSQLContainer postgresContainer() {
            return POSTGRES;
        }
    }

    @Test
    void theConsentOfAnOperativeDecidesTheSearchAndALinkKeepsItsCopy() {
        SourceObject allowed = source(SourceKind.OPERATIVE, "SYN Hero A").toBuilder().name("SYN Hero A").newsConsent(true)
                .pseudonymized(false).build();
        SourceObject refused = source(SourceKind.OPERATIVE, "SYN Hero B").toBuilder().newsConsent(false).build();
        List.of(allowed, refused).forEach(source -> sources.save(new SourceRecord(source, NOW)));
        assertThat(sources.find(allowed.ref()).orElseThrow().source()).isEqualTo(allowed);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cen_source WHERE name IS NULL AND summary IS NULL"
                + " AND image_url IS NULL AND xp IS NULL AND news_consent = false", Integer.class)).isOne();
        assertThat(sources.search("syn hero", List.of("synthetic"), NOW, 20)).containsExactly(allowed);

        SourceObject about = source(SourceKind.MISSION, "SYN Mission");
        sources.save(new SourceRecord(about, NOW));
        SourceRef mission = about.ref();
        Article article = articles.save(Article.draft(UUID.randomUUID(), "delphi-council", mission,
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW).withLinkedOperatives(Set.of(refused.ref())));
        assertThat(articles.findLinkingTo(refused.ref())).containsExactly(article);
        assertThat(articles.findLinkingTo(allowed.ref())).isEmpty();
        assertThat(sources.deleteWithoutArticlesReceivedBefore(NOW.plusSeconds(1))).isZero();
        assertThat(sources.find(refused.ref())).as("an article links to it").isPresent();
        assertThat(sources.find(allowed.ref())).as("its consent exists").isPresent();
    }

    /** A repeated event would be a new object without the copy, and the DCIS repeats a consent for one day only. */
    @Test
    void theRetentionKeepsEveryOperativeWithAConsent() {
        SourceObject allowed = source(SourceKind.OPERATIVE, "SYN Hero").toBuilder().newsConsent(true).build();
        SourceObject refused = source(SourceKind.OPERATIVE, "SYN Hero").toBuilder().newsConsent(false).build();
        SourceObject report = source(SourceKind.REPORT, "SYN Report");
        List.of(allowed, refused, report).forEach(source -> sources.save(new SourceRecord(source, NOW)));

        assertThat(sources.deleteWithoutArticlesReceivedBefore(NOW.plusSeconds(1))).isEqualTo(2);

        assertThat(sources.find(allowed.ref())).isPresent();
        assertThat(sources.find(refused.ref())).isEmpty();
    }

    @Test
    void anOperativeWithoutAStoredDecisionIsNotOffered() {
        SourceObject hero = source(SourceKind.OPERATIVE, "SYN Hero").toBuilder().newsConsent(true).name("SYN Hero")
                .build();
        sources.save(new SourceRecord(hero, NOW));
        assertThat(sources.search("syn hero", List.of("synthetic"), NOW, 20)).containsExactly(hero);
        jdbc.update("UPDATE cen_source SET news_consent = NULL WHERE source_id = ?", hero.ref().id());
        assertThat(sources.search("syn hero", List.of("synthetic"), NOW, 20)).isEmpty();
    }

    @Test
    void theLinksOfAFormerArticleAreUnreadUntilItIsSaved() {
        SourceObject about = source(SourceKind.MISSION, "SYN Mission");
        sources.save(new SourceRecord(about, NOW));
        Article article = articles.save(Article.draft(UUID.randomUUID(), "delphi-council", about.ref(),
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));
        assertThat(articles.findWithUnreadLinks()).isEmpty();
        assertThat(articles.lockWithUnreadLinks(article.id())).isEmpty();

        jdbc.update("UPDATE cen_article SET linked_operatives = NULL");
        assertThat(articles.findWithUnreadLinks()).containsExactly(article.id());
        Article unread = articles.lockWithUnreadLinks(article.id()).orElseThrow();
        assertThat(unread).isEqualTo(article);
        articles.save(unread);
        assertThat(articles.findWithUnreadLinks()).isEmpty();
    }

    @Test
    void aLockReadsTheCopyWithTheEndOfItsConsent() {
        SourceObject hero = source(SourceKind.OPERATIVE, "SYN Hero");
        SourceRecord ended = new SourceRecord(hero, NOW.plusSeconds(5), NOW);
        sources.save(ended);
        assertThat(sources.lock(hero.ref())).contains(ended);
        assertThat(sources.find(hero.ref())).contains(ended);
        assertThat(sources.lockAll(List.of(hero.ref(), new SourceRef(SourceKind.OPERATIVE, UUID.randomUUID()))))
                .containsExactly(hero);
        assertThat(sources.lockAll(List.of())).isEmpty();
        assertThat(sources.lock(new SourceRef(SourceKind.MISSION, hero.ref().id()))).isEmpty();
    }

    @Autowired
    private CampaignPersistencePort campaigns;

    @Test
    void theCampaignOnlyMovesToANewerVersion() {
        jdbc.update("DELETE FROM cen_campaign");
        LocalDate march = LocalDate.of(2018, 3, 31);
        assertThat(campaigns.currentCed()).isEqualTo(Campaign.START);

        assertThat(campaigns.advance(new Campaign(Campaign.ONLY_SLUG, 2, march))).isTrue();
        assertThat(campaigns.advance(new Campaign(Campaign.ONLY_SLUG, 2, march.plusDays(1)))).isFalse();
        assertThat(campaigns.advance(new Campaign(Campaign.ONLY_SLUG, 1, march.plusDays(1)))).isFalse();
        assertThat(campaigns.find()).contains(new Campaign(Campaign.ONLY_SLUG, 2, march));

        assertThat(campaigns.advance(new Campaign(Campaign.ONLY_SLUG, 3, march.plusDays(1)))).isTrue();
        assertThat(campaigns.currentCed()).isEqualTo("2018-04-01");
        jdbc.update("DELETE FROM cen_campaign");
    }

    @Test
    void severalArticlesAreReadByTheirIds() {
        SourceObject source = source(SourceKind.MISSION, "SYN Mission");
        sources.save(new SourceRecord(source, NOW));
        ArticleVariant variant = new ArticleVariant("en", "SYN", "SYN", "SYN");
        Article first = articles.save(Article.draft(UUID.randomUUID(), "delphi-council", source.ref(), variant, NOW));
        Article second = articles.save(Article.draft(UUID.randomUUID(), "synthetic", source.ref(), variant, NOW));
        articles.save(Article.draft(UUID.randomUUID(), "other", source.ref(), variant, NOW));

        assertThat(articles.findAll(List.of(first.id(), UUID.randomUUID(), second.id())))
                .containsExactlyInAnyOrder(first, second);
        assertThat(articles.findAll(List.of())).isEmpty();
    }
}
