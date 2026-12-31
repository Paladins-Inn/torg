/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointCommand;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointQuery;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointShown;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointVisibility;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.application.port.in.LongTextChangedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ShownText;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionXpPersistencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.DecisionPointEvent;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.FactionXpEvent;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointPolicy;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionAward;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Use cases for reading, changing, and rating the decision points of the campaign (ADR-062,
 * {@link DecisionPointVisibility}). A decision point spans one or more factions; a rating books the XP of the factions
 * in their XP accounts and publishes each changed account (ADR-003). Every change writes its history entry after the commit of the change (ADR-053).
 *
 * @author klenkes74
 * @since 2.1.1
 */
@Slf4j
@RequiredArgsConstructor
public class DecisionPointService implements DecisionPointQuery, DecisionPointCommand {
    /** The key of the history entry of a first rating. */
    static final String RATED_KEY = "history.decision-point.rated";
    /** The key of the history entry of a new rating. */
    static final String RERATED_KEY = "history.decision-point.rerated";
    /** The key of the history entry of a booking of XP; {@code {0}} XP, {@code {1}} the point, {@code {2}} balance. */
    static final String BOOKED_KEY = "history.faction.xp-booked";

    @NonNull
    private final DecisionPointPersistencePort persistence;
    @NonNull
    private final FactionPersistencePort factions;
    @NonNull
    private final FactionXpPersistencePort accounts;
    @NonNull
    private final CatalogReferencePort catalog;
    @NonNull
    private final DecisionPointPolicy policy;
    /** The domain events of the changes; their listeners write the history (ADR-053) and send them (ADR-003). */
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;
    /** The current CED of the campaign, the preset of a new object (ADR-062). */
    @NonNull
    private final Supplier<LocalDate> campaignCed;

    @Override
    public Optional<DecisionPoint> findById(final UUID id, final boolean includeDeleted,
                                            final OperativeCaller caller) {
        boolean deleted = DeletedEntries.require(includeDeleted, caller, id);
        Optional<DecisionPoint> result = persistence.findById(id)
                .filter(point -> deleted || !point.isDeleted())
                .filter(point -> DecisionPointVisibility.canRead(point, caller));
        log.debug("Resolved decision point. decisionPoint={}, found={}", id, result.isPresent());
        return result;
    }

    @Override
    public Page<DecisionPoint> search(final DecisionPointFilter filter, final PageRequest request,
                                      final OperativeCaller caller) {
        if (filter.faction() != null) {
            requireKnown(filter.faction());
        }
        DeletedEntries.require(filter.includeDeleted(), caller, null);
        boolean ratedOnly = !DecisionPointVisibility.canReadAll(caller);
        Page<DecisionPoint> result = persistence.search(filter, ratedOnly, OffsetDateTime.now(clock), request);
        log.debug("Searched decision points. faction={}, state={}, ratedOnly={}, page={}/{}, total={}",
                filter.faction(), filter.state(), ratedOnly, result.page(), result.totalPages(),
                result.totalElements());
        return result;
    }

    @Override
    public Page<DecisionPoint> ratedOfFaction(final String faction, final PageRequest request) {
        requireKnown(faction);
        return persistence.search(new DecisionPointFilter(null, faction, DecisionPointState.RATED, false), true,
                OffsetDateTime.now(clock), request);
    }

    @Override
    public DecisionPointState state(final DecisionPoint point) {
        return point.state(clock);
    }

    @Override
    public DecisionPoint newDecisionPoint(final String faction) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        DecisionPoint.DecisionPointBuilder draft = DecisionPoint.builder()
                .earliestStart(now)
                .target(now.plusMonths(DEFAULT_WINDOW_MONTHS))
                .ced(campaignCed.get());
        if (faction != null) {
            draft.faction(faction);
        }
        return draft.build();
    }

    @Override
    public DecisionPoint create(final DecisionPoint point, final String historyEntry, final OperativeCaller caller) {
        log.debug("Creating decision point. caller={}", caller.logId());
        authorizeManager(point.getId(), caller);
        DecisionPoint toSave = point.asNew(clock).withCedOr(campaignCed.get());
        List<Violation> violations = new ArrayList<>(policy.violationsOfNew(toSave, clock));
        unknownFactions(violations, toSave, null);
        validate(toSave.getId(), violations, historyEntry);
        DecisionPoint result = persistence.save(toSave);
        publish(DcisChange.CREATED, result, owner(toSave.getId()), HistoryAction.CREATED, historyEntry, caller);
        log.info("Decision point created. decisionPoint={}, caller={}", result.getId(), caller.logId());
        return result;
    }

    @Override
    public DecisionPoint update(final UUID id, final DecisionPoint changes, final DecisionPointShown shown,
                                final String historyEntry, final OperativeCaller caller) {
        log.debug("Changing decision point. decisionPoint={}, caller={}", id, caller.logId());
        authorizeManager(id, caller);
        DecisionPoint stored = requireActive(id);
        if (shown != null && shown.rated() != stored.isRated()) {
            // A rating makes the decision point public (ADR-062): nobody publishes a draft without knowing it.
            log.info("Decision point not changed: rated by another user. decisionPoint={}", id);
            throw new ConcurrentChangeException(HistoryOwnerType.DECISION_POINT, id);
        }
        DecisionPoint toSave = stored.withDetailsOf(changes.toBuilder().clearFactions()
                .factions(ShownEntries.merge(stored.getFactions(), shown == null ? null : shown.factions(),
                        changes.getFactions())).build(), clock);
        List<Violation> violations = new ArrayList<>(policy.violationsOfChange(stored, toSave));
        unknownFactions(violations, toSave, stored);
        validate(id, violations, historyEntry);
        DecisionPoint result = persistence.save(toSave);
        publish(DcisChange.UPDATED, result, owner(id), HistoryAction.MODIFIED, historyEntry, caller);
        log.info("Decision point changed. decisionPoint={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public void delete(final UUID id, final OperativeCaller caller) {
        log.debug("Deleting decision point. decisionPoint={}, caller={}", id, caller.logId());
        authorizeManager(id, caller);
        Optional<DecisionPoint> stored = persistence.findById(id).filter(point -> !point.isDeleted());
        if (stored.isEmpty()) {
            log.info("Decision point not deleted: not found or deleted already. decisionPoint={}", id);
            return;
        }
        // The rating and the XP of the factions stay (ADR-062): deleting books nothing.
        DecisionPoint saved = persistence.save(stored.get().delete(clock));
        publish(DcisChange.DELETED, saved, owner(id), HistoryAction.DELETED, null, caller);
        log.info("Decision point deleted. decisionPoint={}, caller={}", id, caller.logId());
    }

    @Override
    public DecisionPoint restore(final UUID id, final OperativeCaller caller) {
        log.debug("Restoring decision point. decisionPoint={}, caller={}", id, caller.logId());
        authorizeManager(id, caller);
        DecisionPoint stored = persistence.findById(id).orElseThrow(() -> notFound(id));
        if (!stored.isDeleted()) {
            return stored;
        }
        DecisionPoint result = persistence.save(stored.restore(clock));
        publish(DcisChange.UPDATED, result, owner(id), HistoryAction.RESTORED, null, caller);
        log.info("Decision point restored. decisionPoint={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public DecisionPoint rate(final UUID id, final Map<String, Integer> xp, final Map<String, Integer> expectedXp,
                              final String expectedLongText, final String historyEntry, final OperativeCaller caller) {
        log.debug("Rating decision point. decisionPoint={}, caller={}", id, caller.logId());
        authorizeManager(id, caller);
        DecisionPoint stored = requireActive(id);
        // The rating that the caller saw decides, so neither a second submit nor another organiser rates unseen.
        if (!presentXp(stored).equals(expectedXp == null ? Map.of() : expectedXp)) {
            log.info("Decision point not rated: rated by another user or twice. decisionPoint={}", id);
            throw new ConcurrentChangeException(HistoryOwnerType.DECISION_POINT, id);
        }
        // The rating publishes the long text, so it needs exactly the text that the caller read. An empty text is refused
        // below: there is nothing to publish.
        if (stored.getLongText() != null && !stored.getLongText().isBlank()
                && !ShownText.matches(expectedLongText, stored.getLongText())) {
            log.info("Decision point not rated: another user changed the long text. decisionPoint={}", id);
            throw new LongTextChangedException(id);
        }
        Map<String, Integer> values = xp == null ? Map.of() : xp;
        List<Violation> violations = new ArrayList<>(policy.violationsOfRating(stored, values, clock));
        Map<String, Faction> rated = new TreeMap<>();
        for (String slug : stored.getFactions()) {
            Optional<Faction> faction = factions.findBySlug(slug).filter(found -> !found.isDeleted());
            if (faction.isPresent()) {
                rated.put(slug, faction.get());
            } else {
                violations.add(Violation.of("factions", Violation.UNKNOWN_FACTION, slug));
            }
        }
        // There are no negative XP (decision F45): a booking that would make a balance negative refuses the rating.
        Map<String, FactionXp> booked = new TreeMap<>();
        Map<String, Integer> bookings = new TreeMap<>();
        for (Map.Entry<String, Faction> entry : rated.entrySet()) {
            String slug = entry.getKey();
            Integer value = values.get(slug);
            if (value == null) {
                continue;
            }
            UUID faction = entry.getValue().getId();
            // The first rating adds the XP; a new rating books the difference to the previous one (ADR-062).
            int booking = value - stored.award(slug).map(FactionAward::xp).orElse(0);
            FactionXp account = accounts.find(faction).orElseGet(() -> FactionXp.empty(faction, slug));
            if (!account.canBook(booking)) {
                violations.add(Violation.of("xp." + slug, Violation.XP_NEGATIVE, slug));
            }
            booked.put(slug, account.book(booking, clock));
            bookings.put(slug, booking);
        }
        validate(id, violations, historyEntry);

        List<FactionAward> awards = new ArrayList<>();
        List<EventHistoryEntry> entries = new ArrayList<>();
        List<FactionXp> changedAccounts = new ArrayList<>();
        for (Map.Entry<String, FactionXp> entry : booked.entrySet()) {
            String slug = entry.getKey();
            FactionXp account = entry.getValue();
            int booking = bookings.get(slug);
            FactionXp saved = accounts.save(account);
            if (booking != 0) {
                changedAccounts.add(saved.toBuilder().slug(slug).build());
            }
            entries.add(HistoryEntries.text(HistoryOwnerType.FACTION, account.getFaction(), BOOKED_KEY, false,
                    String.valueOf(booking), id, String.valueOf(account.getBalance())));
            awards.add(new FactionAward(slug, values.get(slug), saved.getBalance()));
            log.debug("Booked XP of a rating. decisionPoint={}, faction={}, xp={}, balance={}",
                    id, slug, booking, saved.getBalance());
        }
        // The entries of the factions come first, as their bookings are stored before the rating.
        entries.add(HistoryEntries.text(HistoryOwnerType.DECISION_POINT, id, stored.isRated() ? RERATED_KEY : RATED_KEY,
                true));
        DecisionPoint result = persistence.save(stored.withRating(awards, clock));
        events.publish(new DecisionPointEvent(DcisChange.RATED, result,
                new EventHistory(caller.profileId(), historyEntry, entries)));
        // The history entries of the bookings belong to the rating above, so the events of the accounts carry none.
        changedAccounts.forEach(account -> events.publish(new FactionXpEvent(DcisChange.BOOKED, account,
                EventHistory.of(caller.profileId(), null))));
        log.info("Decision point rated. decisionPoint={}, again={}, factions={}, caller={}",
                id, stored.isRated(), awards.size(), caller.logId());
        return result;
    }

    /** Publishes the domain event of a change; the history entry comes from it (ADR-053). */
    private void publish(
            final DcisChange change, final DecisionPoint changed, final HistoryOwner owner, final HistoryAction action,
            final String text, final OperativeCaller caller) {
        events.publish(new DecisionPointEvent(change, changed, EventHistory.of(caller.profileId(), text,
                HistoryEntries.change(owner, action))));
    }

    private static Map<String, Integer> presentXp(final DecisionPoint point) {
        return point.getAwards().stream().collect(Collectors.toMap(FactionAward::faction, FactionAward::xp));
    }

    private DecisionPoint requireActive(final UUID id) {
        return persistence.findById(id).filter(point -> !point.isDeleted()).orElseThrow(() -> notFound(id));
    }

    private static DecisionPointNotFoundException notFound(final UUID id) {
        log.info("Decision point not found. decisionPoint={}", id);
        return new DecisionPointNotFoundException(id);
    }

    private void requireKnown(final String faction) {
        if (!catalog.isKnownFaction(faction)) {
            log.info("Decision points not searched: unknown faction. faction={}", faction);
            throw new UnknownFactionException(faction);
        }
    }

    /** Every faction that the change adds must be known; the stored factions stay valid even if deleted later. */
    private void unknownFactions(final List<Violation> violations, final DecisionPoint point,
                                 final DecisionPoint stored) {
        point.getFactions().stream()
                .filter(faction -> stored == null || !stored.isAssignedTo(faction))
                .filter(faction -> !catalog.isKnownFaction(faction))
                .sorted()
                .forEach(faction -> violations.add(Violation.of("factions", Violation.UNKNOWN_FACTION, faction)));
    }

    private void validate(final UUID id, final List<Violation> violations, final String historyEntry) {
        violations.addAll(HistoryEntry.violationsOf("historyEntry", historyEntry));
        if (!violations.isEmpty()) {
            log.info("Decision point not saved: data is invalid. decisionPoint={}, errors={}", id, violations);
            throw new InvalidDecisionPointException(violations);
        }
    }

    private static HistoryOwner owner(final UUID id) {
        // Nobody controls a decision point: ORGA and ADMIN change it and read every entry anyway (ADR-053).
        return new HistoryOwner(HistoryOwnerType.DECISION_POINT, id, null);
    }

    private static void authorizeManager(final UUID id, final OperativeCaller caller) {
        if (!DecisionPointVisibility.canManage(caller)) {
            log.info("Decision point change denied: the caller is neither orga nor admin. caller={}, decisionPoint={}",
                    caller.logId(), id);
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
    }
}
