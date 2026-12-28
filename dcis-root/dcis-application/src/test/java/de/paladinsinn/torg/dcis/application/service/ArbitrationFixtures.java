/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.domain.event.DcisEvent;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;

import java.text.MessageFormat;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Shared synthetic fixtures of the tests of the arbitrations (ADR-060).
 */
final class ArbitrationFixtures {
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:15:30Z"), ZoneOffset.UTC);
    static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);

    static final UUID CLAIMANT_ID = UUID.fromString("00000000-0000-4000-8000-000000000c01");
    static final UUID RESPONDENT_ID = UUID.fromString("00000000-0000-4000-8000-000000000c02");
    static final UUID WITNESS_ID = UUID.fromString("00000000-0000-4000-8000-000000000c03");
    static final UUID ORGA_ID = UUID.fromString("00000000-0000-4000-8000-000000000c04");
    static final UUID JUDGE_ID = UUID.fromString("00000000-0000-4000-8000-000000000c05");
    static final UUID OTHER_JUDGE_ID = UUID.fromString("00000000-0000-4000-8000-000000000c06");
    static final UUID ADMIN_ID = UUID.fromString("00000000-0000-4000-8000-000000000c07");
    static final UUID STRANGER_ID = UUID.fromString("00000000-0000-4000-8000-000000000c08");

    static final OperativeCaller CLAIMANT = new OperativeCaller("syn-claimant", Set.of("HANDLER"), CLAIMANT_ID);
    static final OperativeCaller RESPONDENT = new OperativeCaller("syn-respondent", Set.of("COMMANDER"),
            RESPONDENT_ID);
    static final OperativeCaller ORGA = new OperativeCaller("syn-orga", Set.of("ORGA"), ORGA_ID);
    static final OperativeCaller JUDGE = new OperativeCaller("syn-judge", Set.of("JUDGE"), JUDGE_ID);
    static final OperativeCaller OTHER_JUDGE = new OperativeCaller("syn-judge-b", Set.of("JUDGE"), OTHER_JUDGE_ID);
    static final OperativeCaller ADMIN = new OperativeCaller("syn-admin", Set.of("ADMIN"), ADMIN_ID);
    static final OperativeCaller STRANGER = new OperativeCaller("syn-stranger", Set.of("HANDLER"), STRANGER_ID);
    static final OperativeCaller ANONYMOUS = OperativeCaller.anonymous();
    static final OperativeCaller WITHOUT_PROFILE = new OperativeCaller("syn-no-profile", Set.of("ORGA"));

    /** The English texts of the arbitrations as the bundle has them. */
    private static final Map<String, String> BUNDLE = Map.ofEntries(
            Map.entry("history.owner.arbitration", "arbitration"),
            Map.entry("history.default.created", "Created {0}"),
            Map.entry("history.default.modified", "Modified {0}"),
            Map.entry("history.default.deleted", "Deleted {0}"),
            Map.entry("history.default.restored", "Restored {0}"),
            Map.entry("history.default.concluded", "Concluded {0}"),
            Map.entry("history.default.judge_assigned", "Assigned preceding judge {1}"),
            Map.entry("history.default.judge_removed", "Removed preceding judge {1}"),
            Map.entry("history.default.judge_barred", "Removed preceding judge {1} because of a conflict of interest"),
            Map.entry("history.default.judge_missing", "No judge could be assigned to the {0}"),
            Map.entry("history.default.block_added", "Added user pair {1} and {2} to the blocklist"),
            Map.entry("history.default.block_removed", "Removed user pair {1} and {2} from the blocklist"));

    /** The texts of {@link #BUNDLE}; a key without text answers itself, as the English adapter does. */
    static final HistoryTextPort TEXTS = (key, arguments) -> MessageFormat.format(BUNDLE.getOrDefault(key, key),
            arguments);

    private ArbitrationFixtures() {
        // fixtures
    }

    /**
     * @return a stored, active arbitration of a claimant and a respondent, presided by {@link #JUDGE_ID}.
     */
    static Arbitration arbitration() {
        return Arbitration.builder()
                .id(UUID.randomUUID())
                .version(2)
                .name("SYN Arbitration")
                .subject(ArbitrationSubject.report(UUID.fromString("00000000-0000-4000-8000-0000000000f1")))
                .claim("SYN claim")
                .judge(JUDGE_ID)
                .judgeAssignedAt(NOW.minusDays(3))
                .startedBy(CLAIMANT_ID)
                .party(ArbitrationParty.of(CLAIMANT_ID, ArbitrationPartyRole.CLAIMANT))
                .party(ArbitrationParty.of(RESPONDENT_ID, ArbitrationPartyRole.RESPONDENT))
                .created(NOW.minusDays(3))
                .modified(NOW.minusDays(3))
                .build();
    }

    /**
     * @param id    the id of the profile.
     * @param roles the roles of the profile.
     * @return an active synthetic user profile.
     */
    static UserProfile profile(final UUID id, final UserRole... roles) {
        return UserProfile.builder().id(id).name("SYN " + id).roles(Set.of(roles)).blacklist(Set.of()).build();
    }

    /**
     * @param historyPersistence the mock that receives the history entries.
     * @return an event port that records the events and writes the history entries of the events with the arbitration
     * texts.
     */
    static RecordingEvents events(final HistoryPersistencePort historyPersistence) {
        return new RecordingEvents(new HistoryRecorder(historyPersistence, historyPersistence::append, TEXTS, CLOCK));
    }

    /**
     * An event port that records the published events. The history events ({@link HistoryEvent}) are kept in
     * {@link #history} and {@link #all}; {@link #published} keeps the other events, as before ADR-053. With a
     * {@link HistoryRecorder}, the port writes the history entries of every history event, like the adapter of the
     * module {@code dcis}.
     */
    static final class RecordingEvents implements DcisEventPort {
        /** The events that are no history events. */
        final List<DcisEvent> published = new ArrayList<>();
        /** The history events, in the order of publishing. */
        final List<HistoryEvent> history = new ArrayList<>();
        /** Every event, in the order of publishing. */
        final List<DcisEvent> all = new ArrayList<>();
        /** The entries that the recorder wrote, in order. */
        final List<HistoryEntry> entries = new ArrayList<>();
        private final HistoryRecorder recorder;

        RecordingEvents() {
            this(null);
        }

        RecordingEvents(final HistoryRecorder recorder) {
            this.recorder = recorder;
        }

        @Override
        public void publish(final DcisEvent event) {
            all.add(event);
            if (event instanceof HistoryEvent historyEvent) {
                history.add(historyEvent);
                if (recorder != null) {
                    PendingHistory pending = recorder.record(historyEvent);
                    entries.addAll(pending.store(pending.occurredAt()));
                }
            } else {
                published.add(event);
            }
        }

        /**
         * @param type the type of the history events.
         * @param <T>  the type.
         * @return the history events of the type, in order.
         */
        <T extends HistoryEvent> List<T> history(final Class<T> type) {
            return history.stream().filter(type::isInstance).map(type::cast).toList();
        }

        /**
         * @param type the type of the history event.
         * @param <T>  the type.
         * @return the only history event of the type.
         */
        <T extends HistoryEvent> T single(final Class<T> type) {
            List<T> found = history(type);
            if (found.size() != 1) {
                throw new AssertionError("Expected one " + type.getSimpleName() + ", got " + history);
            }
            return found.get(0);
        }
    }
}
