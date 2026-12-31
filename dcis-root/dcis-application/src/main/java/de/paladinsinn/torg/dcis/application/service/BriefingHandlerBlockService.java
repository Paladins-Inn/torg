/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.BriefingHandlerBlockCommand;
import de.paladinsinn.torg.dcis.application.port.in.BriefingHandlerBlockQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingVisibility;
import de.paladinsinn.torg.dcis.application.port.in.HandlerEntry;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidBriefingException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileVisibility;
import de.paladinsinn.torg.dcis.application.port.out.BriefingHandlerBlockPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.BriefingEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.BriefingHandlerBlock;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Use cases of the handlers blocked from a briefing (ADR-056). The commander of the briefing, {@code JUDGE}, and
 * {@code ADMIN} block and unblock handlers ({@link BriefingVisibility#canBlockHandlers}); a block removes the
 * registrations of the operatives of the handler. Each change writes a {@code private} history entry of the briefing,
 * which the commander, {@code JUDGE}, {@code ORGA}, and {@code ADMIN} read (ADR-053); the blocked handler does not.
 * Logs name the briefing, the handler, and the caller by their ids only.
 *
 * @author klenkes74
 * @since 5.0.1
 */
@Slf4j
@RequiredArgsConstructor
public class BriefingHandlerBlockService implements BriefingHandlerBlockQuery, BriefingHandlerBlockCommand {
    /** Orders the handlers by their names, case-insensitively, then by their ids; hidden profiles last. */
    private static final Comparator<HandlerEntry> ORDER = Comparator
            .comparing((HandlerEntry entry) -> entry.name() == null)
            .thenComparing(entry -> Objects.requireNonNullElse(entry.name(), ""), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(HandlerEntry::id);

    @NonNull
    private final BriefingQuery briefings;
    @NonNull
    private final BriefingPersistencePort persistence;
    @NonNull
    private final BriefingHandlerBlockPersistencePort blocks;
    @NonNull
    private final OperativePersistencePort operatives;
    @NonNull
    private final UserProfilePersistencePort profiles;
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

    @Override
    public List<HandlerEntry> blockedHandlers(
            final String requestedFaction, final UUID briefing, final OperativeCaller caller) {
        Briefing stored = requireManaged(requestedFaction, briefing, caller);
        return entries(blockedOf(briefing), teamOf(stored), caller);
    }

    @Override
    public List<HandlerEntry> blockableHandlers(
            final String requestedFaction, final UUID briefing, final OperativeCaller caller) {
        Briefing stored = requireManaged(requestedFaction, briefing, caller);
        Map<UUID, Operative> team = teamOf(stored);
        Set<UUID> blocked = blockedOf(briefing);
        Set<UUID> candidates = team.values().stream()
                .map(Operative::getOwner)
                .filter(Objects::nonNull)
                .filter(owner -> !owner.equals(stored.getCommander()) && !blocked.contains(owner))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return entries(candidates, team, caller);
    }

    @Override
    public List<HandlerEntry> block(
            final String requestedFaction, final UUID briefing, final UUID handler, final OperativeCaller caller) {
        log.debug("Blocking handler. briefing={}, handler={}, caller={}", briefing, handler, caller.logId());
        Briefing stored = requireManaged(requestedFaction, briefing, caller);
        Map<UUID, Operative> team = teamOf(stored);
        Set<UUID> blocked = blockedOf(briefing);
        requireBlockable(stored, handler, team, blocked, caller);

        if (blocks.save(new BriefingHandlerBlock(briefing, handler, caller.profileId(), OffsetDateTime.now(clock)))) {
            removeRegistrations(stored, handler, team, caller);
            events.publish(new BriefingEvent(DcisChange.NOTED, stored, new EventHistory(caller.profileId(), null,
                    List.of(HistoryEntries.privateAction(HistoryOwner.of(stored), HistoryAction.HANDLER_BLOCKED,
                            handler)))));
            log.info("Handler blocked from briefing. briefing={}, handler={}, caller={}", briefing, handler,
                    caller.logId());
        }
        return entries(blockedOf(briefing), teamOf(stored), caller);
    }

    @Override
    public List<HandlerEntry> unblock(
            final String requestedFaction, final UUID briefing, final UUID handler, final OperativeCaller caller) {
        log.debug("Unblocking handler. briefing={}, handler={}, caller={}", briefing, handler, caller.logId());
        Briefing stored = requireManaged(requestedFaction, briefing, caller);
        if (blocks.delete(briefing, handler)) {
            events.publish(new BriefingEvent(DcisChange.NOTED, stored, new EventHistory(caller.profileId(), null,
                    List.of(HistoryEntries.privateAction(HistoryOwner.of(stored), HistoryAction.HANDLER_UNBLOCKED,
                            handler)))));
            log.info("Handler unblocked from briefing. briefing={}, handler={}, caller={}", briefing, handler,
                    caller.logId());
        }
        return entries(blockedOf(briefing), teamOf(stored), caller);
    }

    // ---- helpers ----

    /**
     * The handler is known to the caller: a profile that the caller may see, the owner of an operative of the team, or
     * a blocked handler. Any other id is rejected like an unknown one, so the answer never reveals a profile that the
     * caller may not see (ADR-056). The commander is never blocked from the own briefing.
     */
    private void requireBlockable(final Briefing briefing, final UUID handler, final Map<UUID, Operative> team,
                                  final Set<UUID> blocked, final OperativeCaller caller) {
        boolean known = handler != null && profiles.findById(handler)
                .filter(profile -> blocked.contains(handler) || UserProfileVisibility.sees(caller, profile)
                        || team.values().stream().anyMatch(operative -> handler.equals(operative.getOwner())))
                .isPresent();
        if (!known) {
            log.info("Handler not blocked: unknown handler. briefing={}, caller={}", briefing.getId(), caller.logId());
            throw new InvalidBriefingException(List.of(Violation.of("handler", Violation.UNKNOWN_HANDLER,
                    String.valueOf(handler))));
        }
        if (handler.equals(briefing.getCommander())) {
            log.info("Handler not blocked: the handler commands the briefing. briefing={}, caller={}",
                    briefing.getId(), caller.logId());
            throw new InvalidBriefingException(List.of(Violation.of("handler", Violation.HANDLER_IS_COMMANDER)));
        }
    }

    /**
     * Removes the registrations of the operatives of the handler; a declined registration stays, with the decline of
     * the commander. The briefing keeps the history entries of the removed registrations (ADR-053).
     */
    private void removeRegistrations(final Briefing briefing, final UUID handler, final Map<UUID, Operative> team,
                                     final OperativeCaller caller) {
        List<UUID> removed = briefing.getTeam().stream()
                .filter(participant -> participant.getStatus() != ParticipationStatus.DECLINED)
                .map(OperativeParticipant::getOperative)
                .filter(operative -> team.containsKey(operative) && handler.equals(team.get(operative).getOwner()))
                .toList();
        if (removed.isEmpty()) {
            return;
        }
        Briefing changed = briefing;
        List<EventHistoryEntry> entries = new ArrayList<>();
        for (UUID operative : removed) {
            changed = changed.withoutParticipant(operative, clock);
            entries.addAll(HistoryEntries.registration(HistoryOwner.of(briefing), HistoryAction.UNREGISTERED,
                    operative, caller.profileId()));
        }
        Briefing saved = persistence.save(changed);
        events.publish(new BriefingEvent(DcisChange.REGISTRATION_CHANGED, saved,
                new EventHistory(caller.profileId(), null, entries)));
        log.info("Registrations removed by a handler block. briefing={}, handler={}, removed={}, caller={}",
                briefing.getId(), handler, removed.size(), caller.logId());
    }

    /** The entries of the handlers, with the names of the profiles that the caller may see. */
    private List<HandlerEntry> entries(final Collection<UUID> handlers, final Map<UUID, Operative> team,
                                       final OperativeCaller caller) {
        Map<UUID, UserProfile> found = profiles.findAllById(handlers).stream()
                .collect(Collectors.toMap(UserProfile::getId, Function.identity()));
        return handlers.stream()
                .map(handler -> new HandlerEntry(handler, nameOf(found.get(handler), caller),
                        team.values().stream().filter(operative -> handler.equals(operative.getOwner()))
                                .map(Operative::getName).sorted().toList()))
                .sorted(ORDER)
                .toList();
    }

    private static String nameOf(final UserProfile profile, final OperativeCaller caller) {
        return profile != null && UserProfileVisibility.sees(caller, profile) ? profile.getName() : null;
    }

    private Set<UUID> blockedOf(final UUID briefing) {
        return blocks.findByBriefing(briefing).stream().map(BriefingHandlerBlock::handler)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** The operatives with a registration for the briefing, by their ids. */
    private Map<UUID, Operative> teamOf(final Briefing briefing) {
        List<UUID> ids = briefing.getTeam().stream().map(OperativeParticipant::getOperative).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return operatives.findByIds(ids).stream().collect(Collectors.toMap(Operative::getId, Function.identity()));
    }

    /**
     * The stored, active briefing whose handler blocks the caller manages. A briefing that the caller may not see looks
     * like a missing one; a briefing that the caller sees but does not manage answers that the access is denied.
     */
    private Briefing requireManaged(final String requestedFaction, final UUID briefing, final OperativeCaller caller) {
        if (briefings.findByIdForRequest(briefing, requestedFaction, false, caller).isEmpty()) {
            log.info("Handler blocks of a briefing that the caller may not see. briefing={}, caller={}",
                    briefing, caller.logId());
            throw new BriefingNotFoundException(requestedFaction, briefing);
        }
        Briefing stored = persistence.findById(briefing).orElseThrow(
                () -> new BriefingNotFoundException(requestedFaction, briefing));
        if (!BriefingVisibility.canBlockHandlers(stored, caller)) {
            log.info("Handler blocks denied: neither the commander nor a judge or an admin. briefing={}, caller={}",
                    briefing, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), briefing);
        }
        return stored;
    }
}
