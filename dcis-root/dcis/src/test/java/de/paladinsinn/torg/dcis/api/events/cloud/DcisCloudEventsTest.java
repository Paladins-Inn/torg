/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.cloud;

import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeScanner;
import de.paladinsinn.torg.core.security.domain.event.RoleChangeCause;
import de.paladinsinn.torg.core.security.domain.event.UserProfileClosed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileCreated;
import de.paladinsinn.torg.core.security.domain.event.UserProfileDeleted;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRenamed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRolesChanged;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationEvent;
import de.paladinsinn.torg.dcis.domain.event.BriefingEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.DebriefEvent;
import de.paladinsinn.torg.dcis.domain.event.DecisionPointEvent;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.FactionEvent;
import de.paladinsinn.torg.dcis.domain.event.FactionXpEvent;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;
import de.paladinsinn.torg.dcis.domain.event.MissionEvent;
import de.paladinsinn.torg.dcis.domain.event.NoteToOperativesEvent;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.event.ReportEvent;
import de.paladinsinn.torg.dcis.domain.event.UserProfileDataEvent;
import de.paladinsinn.torg.dcis.domain.event.CampaignEvent;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionAward;
import de.paladinsinn.torg.dcis.domain.model.FactionFieldSource;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The domain events of the DCIS become the published events of the event catalogue (ADR-003): one class per routing
 * key, the full state as data, and never the history or credentials.
 */
class DcisCloudEventsTest {
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 27, 10, 15, 30, 0, ZoneOffset.UTC);
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-0000000000c1");
    private static final UUID ACTOR = UUID.fromString("90000000-0000-4000-8000-0000000000c2");
    private static final UUID OPERATIVE_A = UUID.fromString("00000000-0000-4000-8000-0000000000c3");
    private static final UUID OPERATIVE_B = UUID.fromString("00000000-0000-4000-8000-0000000000c4");
    private static final UUID PROFILE_A = UUID.fromString("90000000-0000-4000-8000-0000000000c5");
    private static final UUID PROFILE_B = UUID.fromString("90000000-0000-4000-8000-0000000000c6");
    private static final UUID IMAGE = UUID.fromString("00000000-0000-4000-8000-0000000000c7");
    private static final EventHistory HISTORY = EventHistory.of(ACTOR, "Synthetic history text",
            EventHistoryEntry.of(HistoryOwnerType.MISSION, ID, HistoryType.SECRET, "history.default.modified", true,
                    HistoryOwnerType.MISSION));
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** The routing keys of the event catalogue of the DCIS. */
    private static final Set<String> CATALOGUE = Set.of(
            "dcis.operative.created", "dcis.operative.updated", "dcis.operative.deleted",
            "dcis.note-to-operatives.created", "dcis.note-to-operatives.updated", "dcis.note-to-operatives.deleted",
            "dcis.mission.created", "dcis.mission.updated", "dcis.mission.deleted", "dcis.mission.published",
            "dcis.decision-point.created", "dcis.decision-point.updated", "dcis.decision-point.deleted",
            "dcis.decision-point.rated",
            "dcis.campaign.created", "dcis.campaign.updated", "dcis.campaign.deleted",
            "dcis.briefing.created", "dcis.briefing.updated", "dcis.briefing.deleted", "dcis.briefing.rescheduled",
            "dcis.briefing.registration-changed",
            "dcis.debrief.created", "dcis.debrief.updated", "dcis.debrief.deleted",
            "dcis.report.created", "dcis.report.updated", "dcis.report.deleted", "dcis.report.registration-changed",
            "dcis.arbitration.created", "dcis.arbitration.updated", "dcis.arbitration.deleted",
            "dcis.arbitration.judge-assigned", "dcis.arbitration.without-judge", "dcis.arbitration.concluded",
            "dcis.user-profile.created", "dcis.user-profile.updated", "dcis.user-profile.deleted",
            "dcis.faction.created", "dcis.faction.updated", "dcis.faction.deleted",
            "dcis.faction-xp.created", "dcis.faction-xp.updated", "dcis.faction-xp.deleted", "dcis.faction-xp.booked");

    @Test
    void everyClassMatchesARoutingKeyOfTheCatalogueAndItsType() {
        List<Class<?>> classes = CloudEventTypeScanner.scan(List.of(DcisCloudEvents.class.getPackageName()),
                getClass().getClassLoader());

        Set<String> keys = classes.stream().map(type -> type.getAnnotation(CloudEventType.class))
                .peek(annotation -> assertThat(annotation.value())
                        .isEqualTo("de.paladinsinn.torg." + annotation.routingKey() + ".v1"))
                .map(CloudEventType::routingKey).collect(Collectors.toSet());

        assertThat(keys).containsExactlyInAnyOrderElementsOf(CATALOGUE);
        assertThat(classes).hasSize(CATALOGUE.size()).allMatch(CloudEventSubject.class::isAssignableFrom);
    }

    @ParameterizedTest
    @EnumSource(DcisChange.class)
    void everyChangeOfEveryAreaMapsToItsRoutingKeyOrToNothing(final DcisChange change) {
        Map<String, BiFunction<DcisChange, EventHistory, HistoryEvent>> areas = Map.of(
                "note-to-operatives", (c, h) -> new NoteToOperativesEvent(c, note(), h),
                "mission", (c, h) -> new MissionEvent(c, mission(), h),
                "operative", (c, h) -> new OperativeEvent(c, operative(), h),
                "decision-point", (c, h) -> new DecisionPointEvent(c, point(), h),
                "campaign", (c, h) -> new CampaignEvent(c, Campaign.builder().id(ID).ced(Campaign.START).build(), h),
                "briefing", (c, h) -> new BriefingEvent(c, briefing(), h),
                "debrief", (c, h) -> new DebriefEvent(c, debrief(), h),
                "report", (c, h) -> new ReportEvent(c, report(), h),
                "arbitration", (c, h) -> new ArbitrationEvent(c, arbitration(), h));
        areas.forEach((area, factory) -> {
            String key = "dcis." + area + "." + change.name().toLowerCase().replace('_', '-');
            Optional<Object> published = DcisCloudEvents.of(factory.apply(change, HISTORY));
            if (CATALOGUE.contains(key)) {
                assertThat(published).get().satisfies(event -> {
                    assertThat(event.getClass().getAnnotation(CloudEventType.class).routingKey()).isEqualTo(key);
                    assertThat(((CloudEventSubject) event).cloudEventSubject()).isEqualTo(ID.toString());
                });
            } else {
                assertThat(published).as(key).isEmpty();
            }
        });
    }

    @Test
    void theAreasWithoutCatalogueEntriesSendNothing() {
        assertThat(DcisCloudEvents.of(new UserProfileDataEvent(DcisChange.CREATED,
                UserProfile.builder().id(ID).build(), HISTORY))).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(DcisChange.class)
    void everyChangeOfAFactionAndItsXpAccountMapsToItsRoutingKeyOrToNothing(final DcisChange change) {
        Map<String, BiFunction<DcisChange, EventHistory, HistoryEvent>> areas = Map.of(
                "faction", (c, h) -> new FactionEvent(c, faction(), h),
                "faction-xp", (c, h) -> new FactionXpEvent(c, account(), h));
        areas.forEach((area, factory) -> {
            String key = "dcis." + area + "." + change.name().toLowerCase().replace('_', '-');
            Optional<Object> published = DcisCloudEvents.of(factory.apply(change, HISTORY));
            if (CATALOGUE.contains(key)) {
                assertThat(published).as(key).get().satisfies(event -> {
                    assertThat(event.getClass().getAnnotation(CloudEventType.class).routingKey()).isEqualTo(key);
                    assertThat(((CloudEventSubject) event).cloudEventSubject()).isEqualTo(ID.toString());
                });
            } else {
                assertThat(published).as(key).isEmpty();
            }
        });
    }

    @Test
    void theFactionCarriesItsPublicStateWithTheIdsOfItsImagesOnly() {
        JsonNode faction = json(new FactionEvent(DcisChange.UPDATED, faction(), HISTORY));

        assertThat(faction.propertyNames()).containsExactlyInAnyOrder("id", "version", "created", "modified",
                "deleted", "slug", "name", "description", "cosm", "systemName", "logo", "favicon", "symbol",
                "withdrawn");
        assertThat(faction.get("slug").asString()).isEqualTo("syn-faction");
        assertThat(faction.get("cosm").asString()).isEqualTo("syn-cosm");
        assertThat(faction.get("withdrawn").asString()).isEqualTo("2026-12-27T10:15:30Z");
        assertThat(faction.get("logo").get("image").asString()).isEqualTo(IMAGE.toString());
        assertThat(faction.get("logo").get("alt").asString()).isEqualTo("SYN logo");
        assertThat(faction.get("logo").propertyNames()).containsExactlyInAnyOrder("image", "alt");
        assertThat(faction.get("favicon").isNull()).isTrue();
        assertThat(faction.get("symbol").get("alt").isNull()).isTrue();
        assertThat(faction.toString()).doesNotContain("example.invalid", "codexRevision", "Source", "CODEX",
                "Synthetic history text", ACTOR.toString());
    }

    @Test
    void aFactionHidesWhatTheTorgCodexWithholds() {
        Faction withheld = faction().toBuilder().description(null).systemName(null).cosm("unknown")
                .descriptionSource(FactionFieldSource.WITHHELD).systemNameSource(FactionFieldSource.WITHHELD)
                .cosmSource(FactionFieldSource.WITHHELD).build();

        JsonNode faction = json(new FactionEvent(DcisChange.UPDATED, withheld, HISTORY));

        assertThat(faction.get("description").isNull()).isTrue();
        assertThat(faction.get("systemName").isNull()).isTrue();
        assertThat(faction.get("cosm").asString()).isEqualTo("unknown");
        assertThat(faction.toString()).doesNotContain("Synthetic description", "SYN System", "WITHHELD");
    }

    @Test
    void theXpAccountCarriesItsBalanceAndTheIdOfItsFaction() {
        JsonNode booked = json(new FactionXpEvent(DcisChange.BOOKED, account(), HISTORY));

        assertThat(booked.propertyNames()).containsExactlyInAnyOrder("faction", "slug", "balance", "version",
                "modified");
        assertThat(booked.get("faction").asString()).isEqualTo(ID.toString());
        assertThat(booked.get("slug").asString()).isEqualTo("syn-faction");
        assertThat(booked.get("balance").asInt()).isEqualTo(42);
        assertThat(booked.get("version").asInt()).isEqualTo(4);
        assertThat(booked.get("modified").asString()).isEqualTo("2026-12-27T10:15:30Z");
        assertThat(DcisCloudEvents.of(new FactionXpEvent(DcisChange.BOOKED, account(), HISTORY)))
                .get().isInstanceOf(FactionXpBookedV1.class);
    }

    @Test
    void theUserProfilesSendTheirIdAndNameOnly() {
        Instant now = NOW.toInstant();

        assertThat(DcisCloudEvents.of(new UserProfileCreated(PROFILE_A, "SYN Player", now)))
                .contains(new UserProfileCreatedV1(new EventData.UserProfileData(PROFILE_A, "SYN Player")));
        assertThat(DcisCloudEvents.of(new UserProfileRenamed(PROFILE_A, "SYN Renamed", ACTOR, now)))
                .contains(new UserProfileUpdatedV1(new EventData.UserProfileData(PROFILE_A, "SYN Renamed")));
        assertThat(DcisCloudEvents.of(new UserProfileDeleted(PROFILE_A, now)))
                .contains(new UserProfileDeletedV1(new EventData.UserProfileData(PROFILE_A, null)));

        JsonNode data = JSON.valueToTree(DcisCloudEvents.of(new UserProfileCreated(PROFILE_A, "SYN Player", now))
                .orElseThrow());
        assertThat(data.size()).as("only the id and the name").isEqualTo(2);
        assertThat(data.get("name").asString()).isEqualTo("SYN Player");
        assertThat(data.get("id").asString()).isEqualTo(PROFILE_A.toString());
        assertThat(List.of(new UserProfileCreated(PROFILE_A, "SYN Player", now),
                new UserProfileRenamed(PROFILE_A, "SYN Renamed", ACTOR, now), new UserProfileDeleted(PROFILE_A, now)))
                .map(event -> ((CloudEventSubject) DcisCloudEvents.of(event).orElseThrow()).cloudEventSubject())
                .containsOnly(PROFILE_A.toString());
        assertThat(JSON.valueToTree(DcisCloudEvents.of(new UserProfileDeleted(PROFILE_A, now)).orElseThrow())
                .get("name").isNull()).isTrue();
    }

    @Test
    void theRolesTheClosingAndTheDcisDataOfAProfileSendNothing() {
        Instant now = NOW.toInstant();

        assertThat(DcisCloudEvents.of(new UserProfileRolesChanged(PROFILE_A, Set.of("judge"), Set.of(),
                RoleChangeCause.CHANGED, ACTOR, now))).isEmpty();
        assertThat(DcisCloudEvents.of(new UserProfileClosed(PROFILE_A, Set.of("judge"), ACTOR, now))).isEmpty();
        assertThat(DcisCloudEvents.of(new UserProfileDataEvent(DcisChange.UPDATED,
                UserProfile.builder().id(PROFILE_A).build(), HISTORY))).isEmpty();
    }

    @Test
    void theCampaignCarriesItsCedAsADayAndItsFactionsSorted() {
        JsonNode campaign = json(new CampaignEvent(DcisChange.UPDATED, Campaign.builder().id(ID).version(2).created(NOW)
                .slug("syn-campaign").name("SYN").ced(Campaign.START).heroFaction("syn-b").heroFaction("syn-a")
                .villainFaction("syn-c").build(), HISTORY));

        assertThat(campaign.get("ced").asString()).isEqualTo("2017-04-02");
        assertThat(campaign.get("heroFactions")).extracting(JsonNode::asString).containsExactly("syn-a", "syn-b");
        assertThat(campaign.get("villainFactions")).extracting(JsonNode::asString).containsExactly("syn-c");
        assertThat(campaign.get("shortDescription").isNull()).isTrue();
        assertThat(campaign.propertyNames()).containsExactlyInAnyOrder("id", "version", "created", "modified", "deleted",
                "slug", "name", "shortDescription", "ced", "heroFactions", "villainFactions");
    }

    @Test
    void theDataIsTheFullStateWithoutTheHistory() {
        JsonNode mission = json(new MissionEvent(DcisChange.PUBLISHED, mission(), HISTORY));

        assertThat(mission.get("id").asString()).isEqualTo(ID.toString());
        assertThat(mission.get("version").asInt()).isEqualTo(3);
        assertThat(mission.get("created").asString()).isEqualTo("2026-12-27T10:15:30Z");
        assertThat(mission.get("period").asString()).isEqualTo("P1M");
        assertThat(mission.get("factions")).extracting(JsonNode::asString).containsExactly("syn-alpha", "syn-beta");
        assertThat(mission.get("published").asBoolean()).isTrue();
        assertThat(mission.has("data")).isFalse();
        assertThat(mission.toString()).doesNotContain("Synthetic history text", ACTOR.toString(), "history",
                "cloudEventSubject");
    }

    @Test
    void theOperativeCarriesItsGameDataAndOnlyTheIdOfItsOwner() {
        JsonNode operative = json(new OperativeEvent(DcisChange.CREATED, operative(), HISTORY));
        Operative pseudonymized = operative()
                .pseudonymize(java.time.Clock.fixed(NOW.toInstant(), ZoneOffset.UTC));
        JsonNode updated = json(new OperativeEvent(DcisChange.UPDATED, pseudonymized, HISTORY));

        assertThat(operative.get("name").asString()).isEqualTo("Syn Operative");
        assertThat(operative.get("xp").asLong()).isEqualTo(120L);
        assertThat(operative.get("clearance").asString()).isEqualTo(operative().getClearance().name());
        assertThat(operative.get("notes").isNull()).isTrue();
        assertThat(operative.get("pseudonymized").asBoolean()).isFalse();
        assertThat(operative.get("owner").asString()).isEqualTo(PROFILE_A.toString());
        assertThat(operative.has("ownerName")).isFalse();
        assertThat(operative.toString()).doesNotContain("SYN Owner");
        assertThat(updated.get("owner").asString()).as("the deletion keeps the owner").isEqualTo(PROFILE_A.toString());
        assertThat(updated.get("pseudonymized").asBoolean()).isTrue();
        assertThat(updated.get("name").asString()).startsWith(Operative.PSEUDONYM_PREFIX);
        assertThat(updated.get("description").isNull()).isTrue();
    }

    /** Receivers remove the data of a deleted operative by the flag {@code pseudonymized} (ADR-041, ADR-065). */
    @Test
    void theFlagPseudonymizedFollowsTheDataAndNotTheOwner() {
        java.time.Clock clock = java.time.Clock.fixed(NOW.toInstant(), ZoneOffset.UTC);
        Operative deleted = operative().pseudonymize(clock);
        Operative reactivated = deleted.reactivate(clock);
        UUID other = UUID.randomUUID();

        assertPublished(deleted, true, PROFILE_A, "deleted with its owner");
        assertPublished(operative().releaseToOrganisation(clock), true, null, "deleted without an owner");
        assertPublished(deleted.assignOwner(other, clock), true, other, "assigned while deleted");
        assertPublished(reactivated, true, PROFILE_A, "reactivated and unchanged");
        assertPublished(reactivated.toBuilder().name("Syn Reborn").build(), false, PROFILE_A, "renamed");
        assertPublished(reactivated.toBuilder().description("New").build(), false, PROFILE_A, "described again");
        assertPublished(reactivated.toBuilder().portraitUrl("https://example.invalid/p.png").build(), false, PROFILE_A,
                "with a new portrait");
        assertPublished(operative(), false, PROFILE_A, "never deleted");
        assertPublished(operative().toBuilder().owner(null).build(), false, null, "no owner, but not deleted");
    }

    private static void assertPublished(final Operative operative, final boolean pseudonymized, final UUID owner,
                                        final String state) {
        JsonNode published = json(new OperativeEvent(DcisChange.UPDATED, operative, HISTORY));
        assertThat(published.get("pseudonymized").asBoolean()).as(state).isEqualTo(pseudonymized);
        if (owner == null) {
            assertThat(published.get("owner").isNull()).as(state).isTrue();
        } else {
            assertThat(published.get("owner").asString()).as(state).isEqualTo(owner.toString());
        }
    }

    @Test
    void anAssignmentPublishesTheOperativeWithItsPresentOwnerOnly() {
        UUID former = UUID.randomUUID();
        JsonNode assigned = json(new OperativeEvent(DcisChange.UPDATED, operative(), HISTORY,
                new OperativeEvent.OwnerChange(former, PROFILE_A)));

        assertThat(assigned.get("owner").asString()).isEqualTo(PROFILE_A.toString());
        assertThat(assigned.toString()).doesNotContain(former.toString(), ACTOR.toString(), "Synthetic history text",
                "ownerChange");
    }

    @Test
    void theNoteCarriesNoInternalNote() {
        JsonNode note = json(new NoteToOperativesEvent(DcisChange.CREATED, note(), HISTORY));

        assertThat(note.get("internalNote").isNull()).isTrue();
        assertThat(note.toString()).doesNotContain("Synthetic internal note");
        assertThat(note.get("factions")).extracting(JsonNode::asString).containsExactly("syn-alpha");
    }

    @Test
    void theDecisionPointCarriesItsSortedAwards() {
        JsonNode point = json(new DecisionPointEvent(DcisChange.RATED, point(), HISTORY));

        assertThat(point.get("awards")).extracting(award -> award.get("faction").asString())
                .containsExactly("syn-alpha", "syn-beta");
        assertThat(point.get("awards").get(0).get("balanceAfter").asInt()).isEqualTo(12);
        assertThat(point.get("image").asString()).isEqualTo(ID.toString());
    }

    @Test
    void theBriefingAndTheReportCarryTheirTeamsAndTheNameOfTheCommander() {
        JsonNode briefing = json(new BriefingEvent(DcisChange.REGISTRATION_CHANGED, briefing(), HISTORY));
        JsonNode report = json(new ReportEvent(DcisChange.REGISTRATION_CHANGED, report(), HISTORY));
        JsonNode debrief = json(new DebriefEvent(DcisChange.CREATED, debrief(), HISTORY));

        assertThat(briefing.get("commanderName").asString()).isEqualTo("SYN Commander");
        assertThat(briefing.get("team")).extracting(member -> member.get("operative").asString())
                .containsExactly(OPERATIVE_A.toString(), OPERATIVE_B.toString());
        assertThat(briefing.get("team").get(0).get("status").asString()).isEqualTo("CONFIRMED");
        assertThat(briefing.get("maxOperatives").asInt()).isEqualTo(5);
        assertThat(report.get("team").get(0).get("description").asString()).isEqualTo("Synthetic debrief");
        assertThat(report.get("team").get(0).get("success").asString()).isEqualTo("GOOD");
        assertThat(report.get("team")).hasSize(2);
        assertThat(debrief.get("team")).extracting(member -> member.get("operative").asString())
                .containsExactly(OPERATIVE_A.toString(), OPERATIVE_B.toString());
        assertThat(debrief.get("success").asString()).isEqualTo("SUCCESS");
    }

    @Test
    void theArbitrationCarriesItsContentPartiesAndBlocklist() {
        JsonNode arbitration = json(new ArbitrationEvent(DcisChange.CONCLUDED, arbitration(), HISTORY));
        JsonNode withoutSubject = json(new ArbitrationEvent(DcisChange.UPDATED,
                arbitration().toBuilder().subject(null).build(), HISTORY));

        assertThat(arbitration.get("claim").asString()).isEqualTo("Synthetic claim");
        assertThat(arbitration.get("judgment").asString()).isEqualTo("Synthetic judgment");
        assertThat(arbitration.get("subject").get("type").asString()).isEqualTo("BLOCKLIST_ENTRY");
        assertThat(arbitration.get("parties")).extracting(party -> party.get("profile").asString())
                .containsExactly(PROFILE_A.toString(), PROFILE_B.toString());
        assertThat(arbitration.get("blocklist")).hasSize(1);
        assertThat(arbitration.get("blocklist").get(0).get("addedBy").asString()).isEqualTo(ACTOR.toString());
        assertThat(withoutSubject.get("subject").isNull()).isTrue();
    }

    private static JsonNode json(final HistoryEvent event) {
        return JSON.readTree(JSON.writeValueAsString(DcisCloudEvents.of(event).orElseThrow()));
    }

    private static Faction faction() {
        return Faction.builder().id(ID).version(3).created(NOW).modified(NOW).slug("syn-faction").name("SYN Faction")
                .description("Synthetic description").cosm("syn-cosm").cosmId(ACTOR).systemName("SYN System")
                .logo(new FactionImage(IMAGE, "https://example.invalid/logo.png", "SYN logo"))
                .symbol(new FactionImage(IMAGE, null, null)).codexRevision(17L).withdrawn(NOW)
                .descriptionSource(FactionFieldSource.CODEX).build();
    }

    private static FactionXp account() {
        return FactionXp.empty(ID, "syn-faction").toBuilder().balance(42).version(4).modified(NOW).build();
    }

    private static NoteToOperatives note() {
        return NoteToOperatives.builder().id(ID).version(1).created(NOW).name("Syn Note").faction("syn-alpha")
                .description("Synthetic rumour").internalNote("Synthetic internal note").publishDate(NOW).start(NOW)
                .build();
    }

    private static Operative operative() {
        return Operative.builder().id(ID).version(2).created(NOW).faction("syn-alpha").owner(PROFILE_A)
                .ownerName("SYN Owner").name("Syn Operative").occupation("Synthetic occupation").xp(120).money(7)
                .description("Synthetic description").notes("Synthetic notes").build();
    }

    private static Mission mission() {
        return Mission.builder().id(ID).version(3).created(NOW).name("Syn Mission").faction("syn-beta")
                .faction("syn-alpha").start(NOW).period(Period.ofMonths(1)).published(true).build();
    }

    private static DecisionPoint point() {
        return DecisionPoint.builder().id(ID).version(2).created(NOW).name("Syn Point").image(ID)
                .faction("syn-beta").faction("syn-alpha").rated(NOW)
                .award(new FactionAward("syn-beta", 5, 7)).award(new FactionAward("syn-alpha", 10, 12)).build();
    }

    private static Briefing briefing() {
        return Briefing.builder().id(ID).version(1).created(NOW).mission(ID).faction("syn-alpha").commander(ACTOR)
                .commanderName("SYN Commander").date(NOW).timeZone("Europe/Berlin").location("Syn Location")
                .maxOperatives(5)
                .participant(OperativeParticipant.tentative(OPERATIVE_B))
                .participant(OperativeParticipant.tentative(OPERATIVE_A).confirmed())
                .build();
    }

    private static Debrief debrief() {
        return Debrief.builder().id(ID).version(1).created(NOW).briefing(ID).success(OutcomeLevel.SUCCESS)
                .description("Synthetic debrief")
                .operativeDebrief(OperativeDebrief.builder().operative(OPERATIVE_B).description("B")
                        .success(OutcomeLevel.FAILED).build())
                .operativeDebrief(OperativeDebrief.builder().operative(OPERATIVE_A).description("A")
                        .success(OutcomeLevel.GOOD).build())
                .build();
    }

    private static Report report() {
        return Report.builder().id(ID).version(1).created(NOW).name("Syn Report").commander(ACTOR)
                .commanderName("SYN Commander").faction("syn-alpha").note(ID).date(NOW)
                .member(OperativeReportDebrief.tentative(OPERATIVE_B))
                .member(OperativeReportDebrief.tentative(OPERATIVE_A).toBuilder().description("Synthetic debrief")
                        .success(OutcomeLevel.GOOD).build())
                .build();
    }

    private static Arbitration arbitration() {
        return Arbitration.builder().id(ID).version(1).created(NOW).name("Syn Arbitration")
                .subject(ArbitrationSubject.blocklistEntry(ID, PROFILE_A, PROFILE_B)).claim("Synthetic claim")
                .judgment("Synthetic judgment").judge(ACTOR).judgeName("SYN Judge").startedBy(PROFILE_A)
                .startedByName("SYN Player")
                .party(ArbitrationParty.of(PROFILE_B, ArbitrationPartyRole.RESPONDENT))
                .party(ArbitrationParty.of(PROFILE_A, ArbitrationPartyRole.CLAIMANT))
                .block(ArbitrationBlock.of(PROFILE_A, PROFILE_B, ACTOR))
                .build();
    }
}
