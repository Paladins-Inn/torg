/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.domain.model.Operative;

import java.text.MessageFormat;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Shared synthetic fixtures of the service tests of missions, briefings, debriefs, reports, and notes to operatives.
 */
final class ServiceFixtures {
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:15:30Z"), ZoneOffset.UTC);
    static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);
    static final OffsetDateTime EARLIER = NOW.minusDays(10);
    static final OffsetDateTime LATER = NOW.plusDays(10);

    static final String ALPHA = "syn-alpha";
    static final String BETA = "syn-beta";
    /** A faction slug that is valid but not known to the catalogue. */
    static final String UNKNOWN = "syn-unknown";

    static final OperativeCaller ANONYMOUS = OperativeCaller.anonymous();
    static final UUID ORGA_ID = UUID.fromString("00000000-0000-4000-8000-000000000a01");
    static final UUID JUDGE_ID = UUID.fromString("00000000-0000-4000-8000-000000000a02");
    static final UUID ADMIN_ID = UUID.fromString("00000000-0000-4000-8000-000000000a03");
    static final UUID COMMANDER_ID = UUID.fromString("00000000-0000-4000-8000-000000000a04");
    static final UUID OTHER_COMMANDER_ID = UUID.fromString("00000000-0000-4000-8000-000000000a05");
    static final UUID PLAYER_A_ID = UUID.fromString("00000000-0000-4000-8000-000000000a06");
    static final UUID PLAYER_B_ID = UUID.fromString("00000000-0000-4000-8000-000000000a07");
    static final OperativeCaller ORGA = new OperativeCaller("test-orga", Set.of("ORGA"), ORGA_ID);
    static final OperativeCaller JUDGE = new OperativeCaller("test-judge", Set.of("JUDGE"), JUDGE_ID);
    static final OperativeCaller ADMIN = new OperativeCaller("test-admin", Set.of("ADMIN"), ADMIN_ID);
    static final OperativeCaller COMMANDER = new OperativeCaller("test-commander", Set.of("COMMANDER"),
            COMMANDER_ID);
    static final OperativeCaller OTHER_COMMANDER = new OperativeCaller("test-commander-b", Set.of("COMMANDER"),
            OTHER_COMMANDER_ID);
    static final OperativeCaller PLAYER_A = new OperativeCaller("test-player-a", Set.of("PLAYER"), PLAYER_A_ID);
    static final OperativeCaller PLAYER_B = new OperativeCaller("test-player-b", Set.of("PLAYER"), PLAYER_B_ID);
    /** A signed-in caller whose user profile is unknown, for example because the profile was not created yet. */
    static final OperativeCaller WITHOUT_PROFILE = new OperativeCaller("test-no-profile", Set.of("COMMANDER"));

    /** The known factions. */
    static final CatalogReferencePort CATALOG = new CatalogReferencePort() {
        @Override
        public List<String> factions() {
            return List.of(ALPHA, BETA);
        }

        @Override
        public List<String> cosms() {
            return List.of(Operative.CORE_EARTH);
        }
    };

    /** The English texts as the bundle has them; {@code {0}} is the type, {@code {1}} the operative. */
    private static final Map<String, String> BUNDLE = Map.ofEntries(
            Map.entry("history.owner.mission", "mission"),
            Map.entry("history.owner.briefing", "briefing"),
            Map.entry("history.owner.debrief", "debrief"),
            Map.entry("history.owner.report", "report"),
            Map.entry("history.owner.note-to-operative", "note to operatives"),
            Map.entry("history.default.created", "Created {0}"),
            Map.entry("history.default.modified", "Modified {0}"),
            Map.entry("history.default.deleted", "Deleted {0}"),
            Map.entry("history.default.restored", "Restored {0}"),
            Map.entry("history.default.registered", "Registered operative {1}"),
            Map.entry("history.default.confirmed", "Confirmed operative {1}"),
            Map.entry("history.default.declined", "Declined operative {1}"),
            Map.entry("history.default.unregistered", "Unregistered operative {1}"),
            Map.entry("history.default.added", "Added operative {1}"),
            Map.entry("history.default.debriefed", "Debriefed operative {1}"),
            Map.entry("history.default.approved", "Approved operative {1}"),
            Map.entry("history.operative.registered", "Registered for {0} {1}"),
            Map.entry("history.operative.approved", "Approved the registration for {0} {1}"),
            Map.entry("history.operative.confirmed", "Confirmed the registration for {0} {1}"),
            Map.entry("history.operative.declined", "Declined the registration for {0} {1}"),
            Map.entry("history.operative.unregistered", "Unregistered from {0} {1}"),
            Map.entry("history.operative.added", "Added to {0} {1}"),
            Map.entry("history.profile.registered", "Registered operative {1} for {0} {2}"),
            Map.entry("history.profile.approved", "Approved the registration of operative {1} for {0} {2}"),
            Map.entry("history.profile.confirmed", "Confirmed the registration of operative {1} for {0} {2}"),
            Map.entry("history.profile.declined", "Declined the registration of operative {1} for {0} {2}"),
            Map.entry("history.profile.unregistered", "Unregistered operative {1} from {0} {2}"),
            Map.entry("history.profile.added", "Added operative {1} to {0} {2}"),
            Map.entry("history.owner.operative", "operative"),
            Map.entry("history.owner.faction", "faction"),
            Map.entry("history.owner.user-profile", "user profile"),
            Map.entry("history.owner.arbitration", "arbitration"),
            Map.entry("history.owner.decision-point", "world history"),
            Map.entry("history.default.retired", "Retired {0}"),
            Map.entry("history.default.owner_assigned", "Assigned {0} to a new owner"),
            Map.entry("history.default.concluded", "Concluded {0}"),
            Map.entry("history.default.judge_assigned", "Assigned preceding judge {1}"),
            Map.entry("history.default.judge_removed", "Removed preceding judge {1}, who no longer holds the role JUDGE"),
            Map.entry("history.default.judge_barred", "Removed preceding judge {1} because of a conflict of interest"),
            Map.entry("history.default.judge_missing",
                    "No judge could be assigned to the {0}: no judge is free of conflicts"),
            Map.entry("history.default.block_added", "Added user pair {1} and {2} to the arbitration-blocklist"),
            Map.entry("history.default.blacklisted",
                    "Party {1} put the preceding judge {2} on their own blacklist; the assignment stays"),
            Map.entry("history.default.block_removed", "Removed user pair {1} and {2} from the arbitration-blocklist"),
            Map.entry("history.decision-point.rated", "Rated world history"),
            Map.entry("history.decision-point.rerated", "Changed the rating of world history"),
            Map.entry("history.faction.xp-booked", "Booked {0} XP for world history {1}, balance {2}"),
            Map.entry("history.faction.xp-changed", "Changed XP from {0} to {1}"));

    /** The texts of {@link #BUNDLE}; an unknown key fails, so the bundle has every key that a use case uses. */
    static final HistoryTextPort TEXTS = (key, arguments) -> {
        String pattern = BUNDLE.get(key);
        if (pattern == null) {
            throw new IllegalStateException("No test text for the key " + key);
        }
        return MessageFormat.format(pattern, arguments);
    };

    private ServiceFixtures() {
        // fixtures
    }

    static HistoryService history(final HistoryPersistencePort persistence) {
        return new HistoryService(persistence, TEXTS, CLOCK);
    }

    /**
     * @param historyPersistence the mock that receives the history entries.
     * @return an event port that records every published event and writes the history entries of the history events
     * through a real {@link HistoryRecorder}. The entries of user profiles go to the same mock, so that the
     * assertions on {@code historyPersistence.append(...)} see all entries; the routing is tested in
     * {@code HistoryRecorderTest}.
     */
    static ArbitrationFixtures.RecordingEvents events(final HistoryPersistencePort historyPersistence) {
        return new ArbitrationFixtures.RecordingEvents(
                new HistoryRecorder(historyPersistence, historyPersistence::append, TEXTS, CLOCK));
    }

    /**
     * @param owner   the id of the user profile that owns the operative.
     * @param faction the faction of the operative.
     * @return an active synthetic operative.
     */
    static Operative operative(final UUID owner, final String faction) {
        return Operative.builder()
                .id(UUID.randomUUID())
                .faction(faction)
                .owner(owner)
                .ownerName("syn-owner")
                .name("SYN Operative " + owner)
                .occupation("SYN occupation")
                .portraitUrl("https://example.org/syn.png")
                .xp(0)
                .created(EARLIER)
                .modified(EARLIER)
                .build();
    }

    /** @return a string one character longer than a history entry may be. */
    static String tooLongEntry() {
        return "x".repeat(de.paladinsinn.torg.dcis.domain.model.HistoryEntry.MAX_DATA_LENGTH + 1);
    }
}
