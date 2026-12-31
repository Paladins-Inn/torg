/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand.IngestionResult;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.Campaign;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.domain.TeamMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The debriefs in Core Earth News (ADR-065): every debrief is a source of its own with a draft for the faction of its
 * briefing, whatever arrives first, and its team holds only operatives whose handlers consent (ADR-041).
 */
class DebriefIngestionTest {
    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
    private static final Instant GAME = Instant.parse("2026-12-20T18:00:00Z");
    private static final UUID MISSION_ID = new UUID(0, 0xa1);
    private static final UUID BRIEFING_ID = new UUID(0, 0xb1);
    private static final UUID DEBRIEF_ID = new UUID(0, 0xd1);
    private static final UUID HERO = new UUID(0, 0xc1);
    private static final UUID SHY = new UUID(0, 0xc2);
    private static final UUID UNKNOWN = new UUID(0, 0xc3);

    private InMemoryStores.Sources sources;
    private InMemoryStores.Articles articles;
    private SourceIngestionService service;

    @BeforeEach
    void setUp() {
        sources = new InMemoryStores.Sources();
        articles = new InMemoryStores.Articles();
        service = service(sources);
    }

    private SourceIngestionService service(final SourcePersistencePort store) {
        return new SourceIngestionService(store, articles, new InMemoryStores.Campaigns(),
                new InMemoryStores.Templates(), new FactionCatalogue(List.of("delphi-council", "synthetic-faction")),
                Clock.fixed(NOW, ZoneOffset.UTC), UUID::randomUUID, InMemoryStores.LINKS, event -> { });
    }

    private static SourceObject mission(final int version, final String name) {
        return SourceObject.builder().ref(new SourceRef(SourceKind.MISSION, MISSION_ID)).version(version).name(name)
                .summary("SYN mission").factions(Set.of("synthetic-faction")).ced(LocalDate.of(2018, 4, 1)).build();
    }

    private static SourceObject briefing(final int version, final UUID mission) {
        return SourceObject.builder().ref(new SourceRef(SourceKind.BRIEFING, BRIEFING_ID)).version(version)
                .parentId(mission).factions(Set.of("synthetic-faction")).happened(GAME)
                .ced(LocalDate.of(2018, 4, 2)).build();
    }

    private static SourceObject debrief(final int version, final TeamMember... team) {
        return SourceObject.builder().ref(new SourceRef(SourceKind.DEBRIEF, DEBRIEF_ID)).version(version)
                .parentId(BRIEFING_ID).summary("SYN debrief").outcome("GOOD").ced(LocalDate.of(2018, 4, 3))
                .team(List.of(team)).build();
    }

    private static SourceObject hero(final UUID id, final boolean consent) {
        return SourceObject.builder().ref(new SourceRef(SourceKind.OPERATIVE, id)).version(1).name("SYN Hero")
                .newsConsent(consent).newsConsentDeclaration(consent ? "2026-12-31" : null).ced(Campaign.START)
                .cedAssigned(true).factions(Set.of("synthetic-faction")).build();
    }

    private SourceObject stored(final UUID id) {
        return sources.find(new SourceRef(SourceKind.DEBRIEF, id)).orElseThrow().source();
    }

    private List<Article> debriefArticles() {
        return articles.findBySource(new SourceRef(SourceKind.DEBRIEF, DEBRIEF_ID));
    }

    @Test
    void aDebriefAfterItsParentsGetsADraftForTheFactionOfTheBriefing() {
        service.ingest(mission(1, "SYN Mission"));
        service.ingest(briefing(1, MISSION_ID));

        assertThat(service.ingest(debrief(1))).isEqualTo(IngestionResult.CREATED);

        assertThat(stored(DEBRIEF_ID)).satisfies(debrief -> {
            assertThat(debrief.factions()).containsExactly("synthetic-faction");
            assertThat(debrief.happened()).isEqualTo(GAME);
            assertThat(debrief.name()).isEqualTo("SYN Mission");
        });
        assertThat(debriefArticles()).singleElement().extracting(Article::faction).isEqualTo("synthetic-faction");
        assertThat(service.ingest(debrief(1))).isEqualTo(IngestionResult.DUPLICATE);
    }

    @Test
    void aDebriefBeforeItsParentsWaitsForThemAndGivesNoNotice() {
        assertThat(service.ingest(debrief(1))).isEqualTo(IngestionResult.CREATED);
        assertThat(debriefArticles()).as("no faction yet").isEmpty();

        service.ingest(briefing(1, MISSION_ID));
        assertThat(debriefArticles()).singleElement().satisfies(draft -> assertThat(draft.isUneditedDraft()).isTrue());
        Article draft = debriefArticles().getFirst();
        articles.save(draft.withVariant(new ArticleVariant("de", "SYN", "SYN", "SYN"), NOW));

        service.ingest(mission(1, "SYN Mission"));

        assertThat(stored(DEBRIEF_ID).name()).isEqualTo("SYN Mission");
        assertThat(debriefArticles()).singleElement().extracting(Article::notice).as("the first name").isNull();

        service.ingest(mission(2, "SYN Mission renamed"));
        assertThat(stored(DEBRIEF_ID).name()).isEqualTo("SYN Mission renamed");
        assertThat(debriefArticles()).singleElement().extracting(Article::notice)
                .isEqualTo(SourceNotice.SOURCE_CHANGED);
    }

    @Test
    void anUneditedDraftFollowsTheNameOfTheMission() {
        service.ingest(briefing(1, MISSION_ID));
        service.ingest(debrief(1));
        service.ingest(mission(1, "SYN Late Mission"));

        Article draft = debriefArticles().getFirst();
        assertThat(draft.notice()).isNull();
        assertThat(draft.variants().get("en").title()).isEqualTo("SYN Late Mission");
    }

    @Test
    void aChangeOfTheBriefingThatTheDebriefDoesNotUseChangesNoDebrief() {
        service.ingest(mission(1, "SYN Mission"));
        service.ingest(briefing(1, MISSION_ID));
        service.ingest(debrief(1));
        SourceRecord before = sources.find(new SourceRef(SourceKind.DEBRIEF, DEBRIEF_ID)).orElseThrow();

        service.ingest(briefing(2, MISSION_ID).toBuilder().ced(LocalDate.of(2018, 4, 9)).build());

        assertThat(sources.find(new SourceRef(SourceKind.DEBRIEF, DEBRIEF_ID))).contains(before);
    }

    @Test
    void aBriefingWithoutMissionAndADebriefWithoutBriefingStayIncomplete() {
        service.ingest(briefing(1, null));
        service.ingest(debrief(1).toBuilder().parentId(null).build());

        assertThat(stored(DEBRIEF_ID).factions()).isEmpty();
        assertThat(debriefArticles()).isEmpty();
    }

    @Test
    void theFirstMissionOfABriefingGivesNoNotice() {
        service.ingest(briefing(1, null));
        Article draft = articles.findBySource(new SourceRef(SourceKind.BRIEFING, BRIEFING_ID)).getFirst();
        articles.save(draft.withVariant(new ArticleVariant("de", "SYN", "SYN", "SYN"), NOW));

        service.ingest(briefing(2, MISSION_ID));

        assertThat(articles.findBySource(new SourceRef(SourceKind.BRIEFING, BRIEFING_ID))).singleElement()
                .extracting(Article::notice).isNull();
    }

    @Test
    void theTeamKeepsOnlyOperativesWithAConsentAndLosesThemWhenItEnds() {
        service.ingest(hero(HERO, true));
        service.ingest(hero(SHY, false));
        service.ingest(briefing(1, MISSION_ID));

        service.ingest(debrief(1, new TeamMember(HERO, "SYN hero", "GOOD"), new TeamMember(SHY, "SYN shy", "SUCCESS"),
                new TeamMember(UNKNOWN, "SYN unknown", "FAILED")));

        assertThat(stored(DEBRIEF_ID).team()).containsExactly(new TeamMember(HERO, "SYN hero", "GOOD"));

        service.ingest(hero(HERO, false).toBuilder().version(2).build());

        assertThat(stored(DEBRIEF_ID).team()).isEmpty();
    }

    @Test
    void aReportKeepsTheConsentingMembersAndOtherKindsHaveNoTeam() {
        service.ingest(hero(HERO, true));
        SourceObject report = SourceObject.builder().ref(new SourceRef(SourceKind.REPORT, new UUID(0, 0xe1)))
                .version(1).name("SYN Report").factions(Set.of("synthetic-faction"))
                .team(List.of(new TeamMember(HERO, null, "GOOD"), new TeamMember(SHY, null, null))).build();

        service.ingest(report);
        service.ingest(mission(1, "SYN Mission").toBuilder().team(List.of(new TeamMember(SHY, null, null))).build());

        assertThat(sources.find(report.ref()).orElseThrow().source().team()).extracting(TeamMember::operative)
                .containsExactly(HERO);
        assertThat(sources.find(mission(1, "x").ref()).orElseThrow().source().team())
                .as("the event mapping sends no team for a mission; the ingestion does not check it").hasSize(1);
    }

    @Test
    void aMissionCompletesOnlyTheDebriefsOfItsBriefings() {
        service.ingest(briefing(1, MISSION_ID));
        service.ingest(debrief(1));
        // A debrief that names the mission as its parent is no child of the mission.
        SourceObject odd = debrief(1).toBuilder().ref(new SourceRef(SourceKind.DEBRIEF, new UUID(0, 0xd2)))
                .parentId(MISSION_ID).build();
        service.ingest(odd);

        service.ingest(mission(1, "SYN Mission"));

        assertThat(stored(DEBRIEF_ID).name()).isEqualTo("SYN Mission");
        assertThat(stored(odd.ref().id()).name()).isNull();
    }

    @Test
    void aDebriefThatDisappearsMeanwhileIsSkipped() {
        sources.save(new SourceRecord(debrief(1), NOW));
        SourcePersistencePort racing = (SourcePersistencePort) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {SourcePersistencePort.class}, (proxy, method, args) -> {
                    if ("lock".equals(method.getName()) && ((SourceRef) args[0]).kind() == SourceKind.DEBRIEF) {
                        return Optional.empty();
                    }
                    return method.invoke(sources, args);
                });

        assertThat(service(racing).ingest(briefing(1, MISSION_ID))).isEqualTo(IngestionResult.CREATED);

        assertThat(stored(DEBRIEF_ID).factions()).isEmpty();
    }
}
