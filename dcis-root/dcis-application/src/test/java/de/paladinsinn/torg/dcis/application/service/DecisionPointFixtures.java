/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionXpPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;

import java.text.MessageFormat;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ALPHA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.BETA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.NOW;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Synthetic fixtures of the tests of the decision points and the XP accounts (ADR-062): in-memory persistence that
 * checks the versions like the JPA adapters, the English history texts, and two factions.
 */
final class DecisionPointFixtures {
    static final UUID ALPHA_ID = UUID.fromString("00000000-0000-4000-8000-0000000000f1");
    static final UUID BETA_ID = UUID.fromString("00000000-0000-4000-8000-0000000000f2");

    /** The English texts as {@code history-texts.properties} has them. */
    private static final Map<String, String> BUNDLE = Map.of(
            "history.owner.decision-point", "world history",
            "history.default.created", "Created {0}",
            "history.default.modified", "Modified {0}",
            "history.default.deleted", "Deleted {0}",
            "history.default.restored", "Restored {0}",
            "history.decision-point.rated", "Rated world history",
            "history.decision-point.rerated", "Changed the rating of world history",
            "history.faction.xp-booked", "Booked {0} XP for world history {1}, balance {2}",
            "history.faction.xp-changed", "Changed XP from {0} to {1}");

    static final HistoryTextPort TEXTS = (key, arguments) -> MessageFormat.format(BUNDLE.get(key), arguments);

    private DecisionPointFixtures() {
        // fixtures
    }

    /**
     * @param points   the decision points; they receive the entries of the decision points.
     * @param accounts the XP accounts; they receive the entries of the factions.
     * @return an event port that records the events and writes their entries with the texts of this class, so that
     * the tests read the entries of each data object as before ADR-053.
     */
    static ArbitrationFixtures.RecordingEvents events(final Points points, final Accounts accounts) {
        HistoryPersistencePort history = new HistoryPersistencePort() {
            @Override
            public HistoryEntry append(final HistoryEntry entry) {
                (entry.getOwnerType() == HistoryOwnerType.DECISION_POINT ? points.entries : accounts.entries)
                        .add(entry);
                return entry;
            }

            @Override
            public Optional<HistoryEntry> findById(final UUID id) {
                throw new UnsupportedOperationException();
            }

            @Override
            public Set<UUID> lockProfiles(final Set<UUID> profiles) {
                return Set.of();
            }

            @Override
            public boolean lockErasedOperative(final UUID operative, final Integer version) {
                throw new UnsupportedOperationException();
            }

            @Override
            public List<HistoryEntry> findByCreator(
                    final HistoryOwnerType ownerType, final UUID ownerId, final UUID creator) {
                throw new UnsupportedOperationException();
            }

            @Override
            public boolean isFirstController(
                    final HistoryOwnerType ownerType, final UUID ownerId, final UUID controller) {
                throw new UnsupportedOperationException();
            }

            @Override
            public int replaceTexts(final Collection<UUID> ids, final String data, final OffsetDateTime modified) {
                throw new UnsupportedOperationException();
            }

            @Override
            public Page<HistoryEntry> findForController(
                    final HistoryOwnerType ownerType, final UUID ownerId, final Set<HistoryType> types,
                    final UUID controller, final OffsetDateTime privateSince, final boolean includeDeleted,
                    final PageRequest request) {
                throw new UnsupportedOperationException();
            }

            @Override
            public Page<HistoryEntry> find(
                    final HistoryOwnerType ownerType, final UUID ownerId, final Set<HistoryType> types,
                    final UUID privateCreator, final boolean includeDeleted, final PageRequest request) {
                throw new UnsupportedOperationException();
            }
        };
        return new ArbitrationFixtures.RecordingEvents(
                new HistoryRecorder(history, history::append, TEXTS, CLOCK));
    }

    /** @return a valid, not yet persisted draft spanning both factions, with a target in the future. */
    static DecisionPoint draft() {
        return DecisionPoint.builder()
                .name("SYN Decision")
                .shortDescription("Synthetic short description.")
                .longText("Synthetic world history.")
                .earliestStart(NOW.minusDays(30))
                .target(NOW.plusDays(30))
                .faction(ALPHA)
                .faction(BETA)
                .build();
    }

    /**
     * @param target the target time.
     * @return a stored, unrated decision point of both factions with this target time.
     */
    static DecisionPoint stored(final OffsetDateTime target) {
        return draft().asNew(CLOCK).toBuilder().target(target).build();
    }

    /** @return a faction port that knows {@link ServiceFixtures#ALPHA} and {@link ServiceFixtures#BETA}. */
    static FactionPersistencePort factions() {
        FactionPersistencePort result = mock(FactionPersistencePort.class);
        Faction alpha = faction(ALPHA_ID, ALPHA);
        Faction beta = faction(BETA_ID, BETA);
        when(result.findBySlug(ALPHA)).thenReturn(Optional.of(alpha));
        when(result.findBySlug(BETA)).thenReturn(Optional.of(beta));
        when(result.findAllActive()).thenReturn(List.of(alpha, beta));
        return result;
    }

    static Faction faction(final UUID id, final String slug) {
        return Faction.builder().id(id).slug(slug).name("SYN " + slug).cosm(Faction.DEFAULT_COSM)
                .cosmId(Faction.DEFAULT_COSM_ID).created(NOW).modified(NOW).build();
    }

    /** In-memory decision points; versions start at {@code 0} and grow with every save, like JPA. */
    static final class Points implements DecisionPointPersistencePort {
        final Map<UUID, DecisionPoint> stored = new LinkedHashMap<>();
        /** The entries of the decision point that the recorder of {@link #events} wrote. */
        final List<HistoryEntry> entries = new ArrayList<>();
        DecisionPointFilter lastFilter;
        boolean lastRatedOnly;
        OffsetDateTime lastNow;

        DecisionPoint put(final DecisionPoint point) {
            DecisionPoint withVersion = point.getVersion() == null ? point.toBuilder().version(0).build() : point;
            stored.put(withVersion.getId(), withVersion);
            return withVersion;
        }

        @Override
        public Optional<DecisionPoint> findById(final UUID id) {
            return Optional.ofNullable(stored.get(id));
        }

        @Override
        public Page<DecisionPoint> search(final DecisionPointFilter filter, final boolean ratedOnly,
                                          final OffsetDateTime now, final PageRequest request) {
            lastFilter = filter;
            lastRatedOnly = ratedOnly;
            lastNow = now;
            List<DecisionPoint> found = stored.values().stream().filter(point -> !ratedOnly || point.isRated())
                    .toList();
            return new Page<>(found, request.page(), request.size(), found.size());
        }

        @Override
        public DecisionPoint save(final DecisionPoint point) {
            DecisionPoint existing = stored.get(point.getId());
            if (existing != null && point.getVersion() != null && !point.getVersion().equals(existing.getVersion())) {
                throw new ConcurrentChangeException(HistoryOwnerType.DECISION_POINT, point.getId(),
                        point.getVersion(), existing.getVersion());
            }
            DecisionPoint result = point.toBuilder()
                    .version(existing == null ? 0 : existing.getVersion() + 1).build();
            stored.put(result.getId(), result);
            return result;
        }
    }

    /** In-memory XP accounts; versions start at {@code 0} and grow with every save, like JPA. */
    static final class Accounts implements FactionXpPersistencePort {
        final Map<UUID, FactionXp> stored = new LinkedHashMap<>();
        /** The entries of the factions that the recorder of {@link #events} wrote. */
        final List<HistoryEntry> entries = new ArrayList<>();

        void put(final UUID faction, final String slug, final int balance) {
            stored.put(faction, FactionXp.empty(faction, slug).toBuilder().balance(balance).version(4).build());
        }

        @Override
        public Optional<FactionXp> find(final UUID faction) {
            return Optional.ofNullable(stored.get(faction)).map(account -> account.toBuilder().slug(null).build());
        }

        @Override
        public List<FactionXp> findAll() {
            return List.copyOf(stored.values());
        }

        @Override
        public FactionXp save(final FactionXp account) {
            FactionXp existing = stored.get(account.getFaction());
            Integer expected = existing == null ? null : existing.getVersion();
            if (account.getVersion() == null ? expected != null : !account.getVersion().equals(expected)) {
                throw new ConcurrentChangeException(HistoryOwnerType.FACTION, account.getFaction(),
                        account.getVersion(), expected);
            }
            FactionXp result = account.toBuilder().version(expected == null ? 0 : expected + 1).build();
            stored.put(result.getFaction(), result);
            return result;
        }
    }
}
