/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingCommand;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingVisibility;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidBriefingException;
import de.paladinsinn.torg.dcis.application.port.in.MissionVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeBriefing;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.application.port.in.ProfileName;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.DebriefPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.BriefingEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.BriefingPolicy;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Use cases for reading and changing briefings and the registrations of operatives ({@link BriefingVisibility}). A
 * briefing belongs to exactly one faction (tenant, ADR-043) of its mission. Every change, also of a registration,
 * writes its history entry after the commit of the change (ADR-053).
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Slf4j
@RequiredArgsConstructor
public class BriefingService implements BriefingQuery, BriefingCommand {
    @NonNull
    private final BriefingPersistencePort persistence;
    @NonNull
    private final MissionPersistencePort missions;
    @NonNull
    private final OperativePersistencePort operatives;
    @NonNull
    private final DebriefPersistencePort debriefs;
    @NonNull
    private final CatalogReferencePort catalog;
    @NonNull
    private final BriefingPolicy policy;
    /** The domain events of the changes; their listeners write the history (ADR-053) and send them (ADR-003). */
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

    /** The current CED of the campaign, the preset of a new object (ADR-062). */
    @NonNull
    private final Supplier<LocalDate> campaignCed;
    /** The participation restrictions of the gaming sessions (ADR-056, ADR-060). */
    @NonNull
    private final ParticipationRestrictions restrictions;

    /**
     * The use cases without participation restrictions.
     *
     * @param persistence the persistence of the briefings.
     * @param missions    the persistence of the missions.
     * @param operatives  the persistence of the operatives.
     * @param debriefs    the persistence of the debriefs.
     * @param catalog     the known factions.
     * @param policy      the rules of a briefing.
     * @param events      the publisher of the domain events.
     * @param clock       the clock.
     * @param campaignCed the current CED of the campaign.
     */
    // Explicit constructor: the restrictions are optional.
    @SuppressWarnings("java:S107") // the collaborators of the use cases; a parameter object would only repeat them
    public BriefingService(final BriefingPersistencePort persistence, final MissionPersistencePort missions,
                           final OperativePersistencePort operatives, final DebriefPersistencePort debriefs,
                           final CatalogReferencePort catalog, final BriefingPolicy policy, final DcisEventPort events,
                           final Clock clock, final Supplier<LocalDate> campaignCed) {
        this(persistence, missions, operatives, debriefs, catalog, policy, events, clock, campaignCed,
                ParticipationRestrictions.NONE);
    }

    // ---- reading ----

    @Override
    public Optional<Briefing> findByIdForRequest(
            final UUID id, final String requestedFaction, final boolean includeDeleted, final OperativeCaller caller) {
        boolean deleted = DeletedEntries.require(includeDeleted, caller, id);
        Optional<Briefing> result = stored(requestedFaction, id)
                .filter(briefing -> deleted || !briefing.isDeleted())
                .flatMap(briefing -> visible(briefing, caller));
        log.debug("Resolved briefing of the request. briefing={}, requestedFaction={}, found={}",
                id, requestedFaction, result.isPresent());
        return result;
    }

    @Override
    public Page<Briefing> search(
            final String faction, final BriefingFilter filter, final PageRequest request,
            final OperativeCaller caller) {
        requireSignedIn(caller);
        requireKnown(faction);
        DeletedEntries.requireOwnOrManager(filter.includeDeleted(), caller);
        requireOwnCommander(filter.commander(), caller);
        UUID viewer = MissionVisibility.canManage(caller) ? null : caller.viewer();
        Page<Briefing> page = persistence.search(faction, filter, viewer, request);
        log.debug("Searched briefings. faction={}, viewer={}, page={}/{}, total={}",
                faction, viewer, page.page(), page.totalPages(), page.totalElements());

        Map<UUID, Operative> team = operativesOf(page.content());
        return page.map(briefing -> viewer != null && briefing.isDeleted()
                ? listViewOfDeleted(briefing)
                : withVisibleCommander(briefing, handles(briefing, team, caller), caller));
    }

    /**
     * The narrow list view of a deleted briefing for its commander (exception of ADR-007): mission, faction, date,
     * location, commander, and the deletion time, without team.
     */
    private static Briefing listViewOfDeleted(final Briefing briefing) {
        return briefing.toBuilder().clearTeam().build();
    }

    @Override
    public Page<OperativeBriefing> briefingsOfOperative(
            final UUID operative, final String requestedFaction, final boolean includeDeleted,
            final PageRequest request, final OperativeCaller caller) {
        Operative owner = operatives.findById(operative)
                .filter(found -> catalog.isKnownFaction(found.getFaction()))
                .filter(found -> requestedFaction == null || requestedFaction.equals(found.getFaction()))
                .orElseThrow(() -> new OperativeNotFoundException(requestedFaction, operative));
        boolean deleted = DeletedEntries.require(includeDeleted, caller, operative);
        if (caller.isAnonymous()) {
            log.debug("Briefings of an operative are not shown to anonymous callers. operative={}", operative);
            return new Page<>(List.of(), request.page(), request.size(), 0);
        }

        boolean ownsOperative = caller.owns(owner.getOwner());
        UUID viewer = MissionVisibility.canManage(caller) || caller.owns(owner.getOwner()) ? null : caller.viewer();
        Page<Briefing> page = persistence.findByParticipant(operative, deleted, viewer, request);
        List<UUID> briefingIds = page.content().stream().map(Briefing::getId).toList();
        Map<UUID, Mission> missionsById = missions.findByIds(
                        page.content().stream().map(Briefing::getMission).distinct().toList()).stream()
                .collect(Collectors.toMap(Mission::getId, Function.identity()));
        Map<UUID, Debrief> debriefsByBriefing = debriefs.findByBriefings(briefingIds).stream()
                .filter(debrief -> !debrief.isDeleted())
                .collect(Collectors.toMap(Debrief::getBriefing, Function.identity()));
        log.debug("Loaded briefings of an operative. operative={}, viewer={}, total={}",
                operative, viewer, page.totalElements());
        // The debrief, its id, and the personal rating are shown only to callers who may read the debrief
        // (BriefingVisibility): the owner of the operative too needs a confirmed registration, like every handler.
        boolean manager = MissionVisibility.canManage(caller);
        Map<UUID, Operative> operators = manager ? Map.of() : operativesOf(page.content());

        return page.map(briefing -> {
            Optional<Debrief> debrief = Optional.ofNullable(debriefsByBriefing.get(briefing.getId()))
                    .filter(found -> manager || BriefingVisibility.canReadDebrief(briefing,
                            handlesOperator(briefing, operators, caller), caller));
            // The personal rating of a confirmed operative only for the commander, the managers, and the handler
            // (canReadRating); the debrief id, which offers the arbitration, only together with the rating.
            boolean confirmed = briefing.participant(operative)
                    .filter(participant -> participant.getStatus() == ParticipationStatus.CONFIRMED)
                    .isPresent();
            Optional<Debrief> rated = debrief
                    .filter(found -> confirmed && BriefingVisibility.canReadRating(briefing, ownsOperative, caller));
            Optional<OperativeDebrief> rating = rated.flatMap(found -> found.of(operative));
            Mission mission = missionsById.get(briefing.getMission());
            return new OperativeBriefing(
                    briefing.getId(),
                    briefing.getMission(),
                    mission != null ? mission.getName() : null,
                    briefing.getFaction(),
                    briefing.getDate(),
                    briefing.getLocation(),
                    briefing.participant(operative).map(OperativeParticipant::getStatus).orElse(null),
                    !owner.getFaction().equals(briefing.getFaction()),
                    rating.map(OperativeDebrief::getSuccess).orElse(null),
                    rating.map(OperativeDebrief::getDescription).orElse(null),
                    rated.map(Debrief::getId).orElse(null),
                    briefing.getDeleted(), briefing.getCed());
        });
    }

    @Override
    public List<ParticipantTile> participants(
            final UUID briefing, final String requestedFaction, final OperativeCaller caller) {
        return participants(briefing, requestedFaction, false, caller);
    }

    @Override
    public List<ParticipantTile> participants(
            final UUID briefing, final String requestedFaction, final boolean includeDeleted,
            final OperativeCaller caller) {
        Briefing found = findByIdForRequest(briefing, requestedFaction, includeDeleted, caller)
                .orElseThrow(() -> notFound(requestedFaction, briefing));
        Map<UUID, Operative> team = operativesOf(List.of(found));
        return found.getTeam().stream()
                .filter(participant -> team.containsKey(participant.getOperative()))
                .map(participant -> tile(team.get(participant.getOperative()), participant.getStatus(),
                        found.getFaction()))
                .toList();
    }

    @Override
    public List<ParticipantTile> operativesOfMission(
            final UUID mission, final String faction, final OperativeCaller caller) {
        List<Briefing> found = briefingsOfMission(mission, faction, caller);
        Map<UUID, Operative> team = operativesOf(found);
        List<ParticipantTile> result = found.stream()
                .flatMap(briefing -> briefing.getTeam().stream()
                        .filter(participant -> participant.getStatus() == ParticipationStatus.CONFIRMED)
                        .filter(participant -> team.containsKey(participant.getOperative()))
                        .map(participant -> tile(team.get(participant.getOperative()), participant.getStatus(),
                                briefing.getFaction())))
                .collect(Collectors.toMap(ParticipantTile::operative, Function.identity(), (first, second) -> first))
                .values().stream()
                .sorted(Comparator.comparing(ParticipantTile::name).thenComparing(ParticipantTile::operative))
                .toList();
        log.debug("Loaded operatives of a mission. mission={}, faction={}, count={}", mission, faction, result.size());
        return result;
    }

    @Override
    public List<ProfileName> commandersOfMission(
            final UUID mission, final String faction, final OperativeCaller caller) {
        List<Briefing> found = briefingsOfMission(mission, faction, caller);
        Map<UUID, Operative> team = operativesOf(found);
        return found.stream()
                .filter(briefing -> BriefingVisibility.canSeeCommander(briefing, handles(briefing, team, caller),
                        caller))
                .filter(briefing -> briefing.getCommander() != null)
                .map(briefing -> new ProfileName(briefing.getCommander(), briefing.getCommanderName()))
                .distinct()
                .sorted(Comparator.comparing((ProfileName commander) -> Objects.requireNonNullElse(commander.name(), ""),
                        String.CASE_INSENSITIVE_ORDER).thenComparing(ProfileName::id))
                .toList();
    }

    private List<Briefing> briefingsOfMission(final UUID mission, final String faction, final OperativeCaller caller) {
        if (caller.isAnonymous()) {
            return List.of();
        }
        UUID viewer = MissionVisibility.canManage(caller) ? null : caller.viewer();
        return persistence.findByMission(mission, faction, viewer);
    }

    static ParticipantTile tile(
            final Operative operative, final ParticipationStatus status, final String faction) {
        return new ParticipantTile(operative.getId(), operative.getName(), operative.getFaction(),
                operative.getCosm(), operative.getOccupation(), operative.getPortraitUrl(),
                operative.getClearance(), status, !operative.getFaction().equals(faction), operative.isRetired());
    }

    @Override
    public boolean mayRegister(
            final String requestedFaction, final UUID briefing, final UUID operative, final OperativeCaller caller) {
        Optional<Briefing> found = stored(requestedFaction, briefing).filter(stored -> !stored.isDeleted());
        Optional<Operative> registrant = operatives.findById(operative);
        if (found.isEmpty() || registrant.isEmpty() || registrant.get().isRetired()) {
            return false;
        }
        boolean editor = BriefingVisibility.canEdit(found.get(), caller);
        if (!editor && visible(found.get(), caller).isEmpty()) {
            return false;
        }
        Optional<OperativeParticipant> existing = found.get().participant(operative);
        return BriefingVisibility.canRegister(found.get(), registrant.get(), caller)
                && (existing.isEmpty() || (BriefingVisibility.canLiftDecline(found.get(), caller)
                        && existing.get().getStatus() == ParticipationStatus.DECLINED))
                && !found.get().isFull()
                && !restricted(found.get(), registrant.get());
    }

    @Override
    public List<Operative> addableOperatives(
            final UUID briefing, final String requestedFaction, final OperativeCaller caller) {
        Optional<Briefing> found = addableTarget(briefing, requestedFaction, caller);
        if (found.isEmpty()) {
            return List.of();
        }
        List<Operative> result = addableOf(found.get(), found.get().getFaction(), sessionOf(found.get()));
        log.debug("Listed operatives to add. briefing={}, found={}", briefing, result.size());
        return result;
    }

    @Override
    public List<Operative> addableOperativesOfOtherFactions(
            final UUID briefing, final String requestedFaction, final OperativeCaller caller) {
        Optional<Briefing> found = addableTarget(briefing, requestedFaction, caller);
        if (found.isEmpty()) {
            return List.of();
        }
        ParticipationRestrictions.Session session = sessionOf(found.get());
        List<Operative> result = catalog.factions().stream()
                .filter(faction -> !faction.equals(found.get().getFaction()))
                .flatMap(faction -> addableOf(found.get(), faction, session).stream())
                .toList();
        log.debug("Listed operatives of other factions to add. briefing={}, found={}", briefing, result.size());
        return result;
    }

    /** The active briefing whose operatives the caller may add: the commander, JUDGE, and ADMIN; ORGA does not add. */
    private Optional<Briefing> addableTarget(final UUID briefing, final String requestedFaction,
                                             final OperativeCaller caller) {
        Optional<Briefing> found = stored(requestedFaction, briefing)
                .filter(stored -> !stored.isDeleted())
                .filter(stored -> stored.isCommandedBy(caller.profileId()) || BriefingVisibility.confirmsAlways(caller));
        if (found.isEmpty()) {
            log.debug("No operatives to add. briefing={}, caller={}", briefing, caller.logId());
        }
        return found;
    }

    /**
     * The active operatives of the faction without a confirmed registration for the briefing whose handlers no
     * participation restriction keeps out of the session.
     */
    private List<Operative> addableOf(final Briefing target, final String faction,
                                      final ParticipationRestrictions.Session session) {
        return SelectableEntries.of(
                request -> operatives.search(faction, OperativeFilter.all(), request),
                operative -> target.participant(operative.getId())
                        .filter(participant -> participant.getStatus() == ParticipationStatus.CONFIRMED)
                        .isEmpty()
                        && !session.blocks(operative.getOwner()));
    }

    // ---- changing ----

    @Override
    public Briefing create(final Briefing briefing, final String historyEntry, final OperativeCaller caller) {
        log.debug("Creating briefing. mission={}, faction={}, caller={}",
                briefing.getMission(), briefing.getFaction(), caller.logId());
        if (!BriefingVisibility.canCreate(caller)) {
            log.info("Briefing not created: the caller is no commander. caller={}", caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), briefing.getId());
        }

        if (caller.profileId() == null) {
            // The commander of a briefing is a user profile (ADR-056); a caller without one cannot command it.
            log.info("Briefing not created: the caller has no user profile.");
            throw new OperativeAccessDeniedException(caller.logId(), briefing.getId());
        }

        Briefing toSave = briefing.asNew(caller.profileId(), clock).withCedOr(campaignCed.get());
        Optional<Mission> mission = Optional.ofNullable(toSave.getMission())
                .flatMap(missions::findById)
                .filter(found -> !found.isDeleted())
                .filter(found -> MissionVisibility.canRead(found, caller));
        List<Violation> violations = new ArrayList<>(policy.violationsOf(toSave));
        if (toSave.getMission() != null && mission.isEmpty()) {
            violations.add(Violation.of("mission", Violation.UNKNOWN_MISSION));
        }
        mission.ifPresent(found -> violations.addAll(factionViolations(toSave, found)));
        mission.ifPresent(found -> violations.addAll(dateViolations(toSave, found)));
        validate(toSave, violations, historyEntry);

        Briefing result = persistence.save(toSave);
        publish(DcisChange.CREATED, result, HistoryOwner.of(toSave), HistoryAction.CREATED, historyEntry, caller);
        log.info("Briefing created. briefing={}, mission={}, faction={}, caller={}",
                result.getId(), result.getMission(), result.getFaction(), caller.logId());
        return result;
    }

    @Override
    public Briefing update(
            final String requestedFaction, final UUID id, final Briefing changes, final String historyEntry,
            final OperativeCaller caller) {
        log.debug("Changing briefing. briefing={}, caller={}", id, caller.logId());
        Briefing stored = requireActive(requestedFaction, id);
        authorizeEdit(stored, caller);

        Briefing toSave = withTentativeMismatches(stored, stored.withDetailsOf(changes, clock));
        List<Violation> violations = new ArrayList<>(policy.violationsOf(toSave));
        missions.findById(toSave.getMission()).ifPresent(mission -> {
            violations.addAll(factionViolations(toSave, mission));
            violations.addAll(dateViolations(toSave, mission));
        });
        validate(toSave, violations, historyEntry);
        if (rescheduled(stored, toSave) && sessionOf(toSave).isRestricted()) {
            // A new date does not bypass the restrictions: the participants must be able to share the session.
            log.info("Briefing not rescheduled: a participation restriction applies. briefing={}, caller={}",
                    id, caller.logId());
            throw invalid(toSave, Violation.of("date", Violation.PARTICIPATION_BLOCKED));
        }

        Briefing result = persistence.save(toSave);
        publish(rescheduled(stored, result) ? DcisChange.RESCHEDULED : DcisChange.UPDATED, result,
                HistoryOwner.of(toSave), HistoryAction.MODIFIED, historyEntry, caller);
        log.info("Briefing changed. briefing={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public void delete(final String requestedFaction, final UUID id, final OperativeCaller caller) {
        log.debug("Deleting briefing. briefing={}, caller={}", id, caller.logId());
        Optional<Briefing> stored = stored(requestedFaction, id);
        if (stored.isEmpty()) {
            log.info("Briefing not deleted: not found. briefing={}", id);
            return;
        }
        authorizeEdit(stored.get(), caller);
        if (stored.get().isDeleted()) {
            return;
        }

        Briefing saved = persistence.save(stored.get().delete(clock));
        publish(DcisChange.DELETED, saved, HistoryOwner.of(stored.get()), HistoryAction.DELETED, null, caller);
        log.info("Briefing deleted. briefing={}, caller={}", id, caller.logId());
    }

    @Override
    public Briefing restore(final String requestedFaction, final UUID id, final OperativeCaller caller) {
        log.debug("Restoring briefing. briefing={}, caller={}", id, caller.logId());
        Briefing stored = stored(requestedFaction, id).orElseThrow(() -> notFound(requestedFaction, id));
        authorizeEdit(stored, caller);
        if (!stored.isDeleted()) {
            return stored;
        }

        Briefing result = persistence.save(stored.restore(clock));
        publish(DcisChange.UPDATED, result, HistoryOwner.of(stored), HistoryAction.RESTORED, null, caller);
        log.info("Briefing restored. briefing={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public Briefing register(
            final String requestedFaction, final UUID briefing, final UUID operative, final OperativeCaller caller) {
        log.debug("Registering operative. briefing={}, operative={}, caller={}", briefing, operative, caller.logId());
        Briefing stored = requireActive(requestedFaction, briefing);
        boolean editor = BriefingVisibility.canEdit(stored, caller);
        if (!editor && visible(stored, caller).isEmpty()) {
            // A handler sees the briefings of published missions only; any other briefing looks like a missing one.
            throw notFound(requestedFaction, briefing);
        }
        Operative registrant = requireOperative(operative);
        if (!BriefingVisibility.canRegister(stored, registrant, caller)) {
            log.info("Registration denied: not the handler of the operative. caller={}, operative={}",
                    caller.logId(), operative);
            throw new OperativeAccessDeniedException(caller.logId(), operative);
        }
        if (registrant.isRetired()) {
            throw invalid(stored, Violation.of("operative", Violation.RETIRED));
        }

        Optional<OperativeParticipant> existing = stored.participant(operative);
        if (existing.filter(participant -> participant.getStatus() != ParticipationStatus.DECLINED).isPresent()) {
            log.debug("Operative is registered already. briefing={}, operative={}", briefing, operative);
            return stored;
        }
        if (existing.isPresent() && !BriefingVisibility.canLiftDecline(stored, caller)) {
            // Only the commander, JUDGE, or ADMIN lift a decline; an orga does not.
            throw invalid(stored, Violation.of("operative", Violation.REGISTRATION_BLOCKED));
        }
        requireUnrestricted(stored, registrant, caller);
        requireOpenPlace(stored);

        // Whoever registers gives the consent of the own side. Across factions the commander consents only with the
        // acknowledgement of the mismatch, which only the confirmation asks for.
        boolean crossFaction = !registrant.getFaction().equals(stored.getFaction());
        OperativeParticipant registration = OperativeParticipant.registered(operative,
                caller.owns(registrant.getOwner()), stored.isCommandedBy(caller.profileId()) && !crossFaction);
        return change(stored, registration, HistoryAction.REGISTERED, caller);
    }

    @Override
    public Briefing confirm(
            final String requestedFaction, final UUID briefing, final UUID operative,
            final boolean factionMismatchAcknowledged, final boolean expectedDeclined,
            final OperativeCaller caller) {
        log.debug("Confirming registration. briefing={}, operative={}, caller={}", briefing, operative, caller.logId());
        Briefing stored = requireActive(requestedFaction, briefing);
        OperativeParticipant participant = requireParticipant(stored, operative);
        Operative registrant = requireOperative(operative);
        boolean crossFaction = !registrant.getFaction().equals(stored.getFaction());
        boolean owns = caller.owns(registrant.getOwner());
        boolean commands = stored.isCommandedBy(caller.profileId());
        boolean confirmed = participant.getStatus() == ParticipationStatus.CONFIRMED;
        boolean declined = participant.getStatus() == ParticipationStatus.DECLINED;
        boolean party = BriefingVisibility.confirmsAlways(caller) || owns || commands;
        if (declined && owns && !commands && !BriefingVisibility.confirmsAlways(caller)) {
            // Only the commander, JUDGE, or ADMIN lift a decline; the owner can not confirm it away.
            throw invalid(stored, Violation.of("operative", Violation.REGISTRATION_BLOCKED));
        }
        if (!BriefingVisibility.canConfirm(stored, participant, owns, caller) && !(confirmed && party)) {
            log.info("Confirmation denied. caller={}, briefing={}, operative={}, crossFaction={}",
                    caller.logId(), briefing, operative, crossFaction);
            throw new OperativeAccessDeniedException(caller.logId(), briefing);
        }
        if (confirmed) {
            // Nothing to confirm: a confirmed registration needs no acknowledgement again.
            return stored;
        }
        if (declined != expectedDeclined) {
            // Nobody lifts a decline without having seen it.
            log.info("Registration not confirmed: the status changed. briefing={}, operative={}", briefing, operative);
            throw new ConcurrentChangeException(HistoryOwnerType.BRIEFING, briefing);
        }
        if (crossFaction && !factionMismatchAcknowledged) {
            throw invalid(stored, Violation.of("operative", Violation.FACTION_MISMATCH,
                    registrant.getFaction(), stored.getFaction()));
        }
        // A restriction added after the registration keeps the operative out as well.
        requireUnrestricted(stored, registrant, caller);

        // A lifted decline starts without consents: a consent of an old row never completes the confirmation.
        OperativeParticipant base = declined ? participant.declined() : participant;
        OperativeParticipant consented = BriefingVisibility.confirmsAlways(caller) ? base.confirmed()
                : base.withConsent(owns, commands);
        if (consented.getStatus() != ParticipationStatus.CONFIRMED) {
            // One side consented; the registration waits for the other side.
            return change(stored, consented, HistoryAction.APPROVED, caller);
        }
        requireOpenPlace(stored);
        return change(stored, consented, HistoryAction.CONFIRMED, caller);
    }

    @Override
    public Briefing add(
            final String requestedFaction, final UUID briefing, final UUID operative,
            final boolean factionMismatchAcknowledged, final OperativeCaller caller) {
        log.debug("Adding operative. briefing={}, operative={}, caller={}", briefing, operative, caller.logId());
        Briefing stored = requireActive(requestedFaction, briefing);
        Operative added = requireOperative(operative);
        boolean crossFaction = !added.getFaction().equals(stored.getFaction());
        boolean commands = stored.isCommandedBy(caller.profileId());
        boolean confirmsAlways = BriefingVisibility.confirmsAlways(caller);
        // The add is the consent of the commander; JUDGE and ADMIN confirm at once. ORGA never confirms, so ORGA does
        // not add.
        if (!commands && !confirmsAlways) {
            log.info("Operative not added: neither the commander nor a judge or an admin. caller={}, briefing={},"
                    + " operative={}", caller.logId(), briefing, operative);
            throw new OperativeAccessDeniedException(caller.logId(), briefing);
        }
        if (added.isRetired()) {
            throw invalid(stored, Violation.of("operative", Violation.RETIRED));
        }
        // A declined registration does not count: the add starts a new registration, as a new registration does.
        Optional<OperativeParticipant> existing = stored.participant(operative)
                .filter(participant -> participant.getStatus() != ParticipationStatus.DECLINED);
        if (existing.filter(participant -> participant.getStatus() == ParticipationStatus.CONFIRMED
                || (!confirmsAlways && participant.isCommanderConsent())).isPresent()) {
            log.debug("Operative takes part already or has the consent of the commander. briefing={}, operative={}",
                    briefing, operative);
            return stored;
        }
        if (crossFaction && !factionMismatchAcknowledged) {
            throw invalid(stored, Violation.of("operative", Violation.FACTION_MISMATCH,
                    added.getFaction(), stored.getFaction()));
        }
        requireUnrestricted(stored, added, caller);
        if (stored.getReservedPlaces() == 0) {
            requireOpenPlace(stored);
        }

        OperativeParticipant registration = existing
                .orElseGet(() -> OperativeParticipant.registered(operative, false, false));
        // JUDGE and ADMIN confirm at once, also when they command the briefing (as in confirm).
        OperativeParticipant result = confirmsAlways
                ? registration.confirmed()
                : registration.withConsent(caller.owns(added.getOwner()), true);
        Briefing saved = persistence.save(stored.withAddedParticipant(result, clock));
        publishRegistration(saved, HistoryAction.ADDED, operative, caller);
        log.info("Operative added. briefing={}, operative={}, status={}, reservedPlaces={}, caller={}",
                briefing, operative, result.getStatus(), saved.getReservedPlaces(), caller.logId());
        return saved;
    }

    @Override
    public Briefing decline(
            final String requestedFaction, final UUID briefing, final UUID operative, final OperativeCaller caller) {
        log.debug("Declining registration. briefing={}, operative={}, caller={}", briefing, operative, caller.logId());
        Briefing stored = requireActive(requestedFaction, briefing);
        OperativeParticipant participant = requireParticipant(stored, operative);
        Operative registrant = requireOperative(operative);
        if (!BriefingVisibility.canDecline(stored, participant, caller.owns(registrant.getOwner()), caller)) {
            log.info("Decline denied. caller={}, briefing={}, operative={}", caller.logId(), briefing, operative);
            throw new OperativeAccessDeniedException(caller.logId(), briefing);
        }
        if (participant.getStatus() == ParticipationStatus.DECLINED) {
            return visibleTo(stored, caller);
        }

        // The decline takes back both consents.
        return visibleTo(change(stored, participant.declined(), HistoryAction.DECLINED, caller), caller);
    }

    @Override
    public Briefing unregister(
            final String requestedFaction, final UUID briefing, final UUID operative, final OperativeCaller caller) {
        log.debug("Removing registration. briefing={}, operative={}, caller={}", briefing, operative, caller.logId());
        Briefing stored = requireActive(requestedFaction, briefing);
        OperativeParticipant participant = requireParticipant(stored, operative);
        Operative registrant = requireOperative(operative);
        if (!BriefingVisibility.canRegister(stored, registrant, caller)) {
            log.info("Removal denied: not the handler of the operative. caller={}, operative={}",
                    caller.logId(), operative);
            throw new OperativeAccessDeniedException(caller.logId(), operative);
        }
        if (participant.getStatus() == ParticipationStatus.DECLINED
                && !BriefingVisibility.canLiftDecline(stored, caller)) {
            // The handler can not lift the block of the commander by removing the declined registration.
            throw invalid(stored, Violation.of("operative", Violation.REGISTRATION_BLOCKED));
        }

        Briefing result = persistence.save(stored.withoutParticipant(operative, clock));
        publishRegistration(result, HistoryAction.UNREGISTERED, operative, caller);
        log.info("Registration removed. briefing={}, operative={}, caller={}", briefing, operative, caller.logId());
        // A handler without another registered operative no longer sees the commander.
        return withVisibleCommander(result, handles(result, operativesOf(List.of(result)), caller), caller);
    }

    // ---- helpers ----

    /**
     * Refuses the operative if a participation restriction keeps its handler out of the session (ADR-056, ADR-060).
     * The answer and the log name no cause and no other user.
     */
    private void requireUnrestricted(final Briefing briefing, final Operative operative,
                                     final OperativeCaller caller) {
        if (restricted(briefing, operative)) {
            log.info("Registration refused: a participation restriction applies. briefing={}, operative={}, caller={}",
                    briefing.getId(), operative.getId(), caller.logId());
            throw invalid(briefing, Violation.of("operative", Violation.PARTICIPATION_BLOCKED));
        }
    }

    private boolean restricted(final Briefing briefing, final Operative operative) {
        return sessionOf(briefing).blocks(operative.getOwner());
    }

    /**
     * The restrictions of the session of the briefing: its participants are the commander and the handlers of the
     * operatives with a confirmed registration.
     */
    private ParticipationRestrictions.Session sessionOf(final Briefing briefing) {
        if (restrictions == ParticipationRestrictions.NONE) {
            return ParticipationRestrictions.Session.OPEN;
        }
        Map<UUID, Operative> team = operativesOf(List.of(briefing));
        List<UUID> participants = new ArrayList<>();
        participants.add(briefing.getCommander());
        briefing.getTeam().stream()
                .filter(participant -> participant.getStatus() == ParticipationStatus.CONFIRMED)
                .map(participant -> team.get(participant.getOperative()))
                .filter(Objects::nonNull)
                .map(Operative::getOwner)
                .forEach(participants::add);
        return restrictions.session(briefing.getId(), participants);
    }

    private Briefing change(final Briefing stored, final OperativeParticipant participant,
                            final HistoryAction action, final OperativeCaller caller) {
        Briefing result = persistence.save(stored.withParticipant(participant, clock));
        publishRegistration(result, action, participant.getOperative(), caller);
        log.info("Registration changed. briefing={}, operative={}, status={}, caller={}",
                stored.getId(), participant.getOperative(), participant.getStatus(), caller.logId());
        return result;
    }

    /** Publishes the domain event of a change; the history entry comes from it (ADR-053). */
    private void publish(
            final DcisChange change, final Briefing changed, final HistoryOwner owner, final HistoryAction action,
            final String text, final OperativeCaller caller) {
        events.publish(new BriefingEvent(change, changed, EventHistory.of(caller.profileId(), text,
                HistoryEntries.change(owner, action))));
    }

    /**
     * Publishes the domain event of a change of a registration; its listener writes the entries of the briefing, the
     * operative, and the acting user profile in this transaction (ADR-053).
     */
    private void publishRegistration(
            final Briefing saved, final HistoryAction action, final UUID operative, final OperativeCaller caller) {
        events.publish(new BriefingEvent(DcisChange.REGISTRATION_CHANGED, saved, new EventHistory(caller.profileId(),
                null, HistoryEntries.registration(HistoryOwner.of(saved), action, operative, caller.profileId()))));
    }

    /** The date, the time zone, or the location of the briefing changed (event {@code rescheduled}). */
    private static boolean rescheduled(final Briefing before, final Briefing after) {
        return !Objects.equals(before.getDate(), after.getDate())
                || !Objects.equals(before.getTimeZone(), after.getTimeZone())
                || !Objects.equals(before.getLocation(), after.getLocation());
    }

    /**
     * A change of the faction must not bypass the faction rule: the confirmed registrations of operatives of another
     * faction than the new one become tentative again without the consent of the commander, so the commander (or
     * {@code JUDGE} or {@code ADMIN}) confirms them anew; the consent of the owner stays.
     *
     * <p>Only confirmed mismatching registrations lose the consent of the commander. The consents of tentative and
     * declined registrations stay, by decision of the user (2026-12-23): an owner can therefore still complete a
     * registration of another faction whose commander consent was given before the change.</p>
     */
    private Briefing withTentativeMismatches(final Briefing stored, final Briefing changed) {
        if (Objects.equals(stored.getFaction(), changed.getFaction())) {
            return changed;
        }
        Map<UUID, Operative> team = operativesOf(List.of(changed));
        Briefing result = changed;
        for (OperativeParticipant participant : changed.getTeam()) {
            Operative operative = team.get(participant.getOperative());
            // Only confirmed registrations are reset: the consents of tentative and declined registrations stay after a
            // change of the faction, by decision of the user (2026-12-23).
            if (participant.getStatus() == ParticipationStatus.CONFIRMED && operative != null
                    && !operative.getFaction().equals(changed.getFaction())) {
                log.info("Confirmation reset by a change of the faction. briefing={}, operative={}",
                        changed.getId(), participant.getOperative());
                result = result.withParticipant(participant.withoutCommanderConsent(), clock);
            }
        }
        return result;
    }

    /**
     * The briefing as the caller may see it: empty if the caller may not see it at all, without commander if the
     * caller may see the briefing but not its commander.
     */
    private Optional<Briefing> visible(final Briefing briefing, final OperativeCaller caller) {
        boolean handles = handles(briefing, operativesOf(List.of(briefing)), caller);
        return missions.findById(briefing.getMission())
                .filter(mission -> BriefingVisibility.canRead(briefing, mission, handles, caller))
                .map(mission -> withVisibleCommander(briefing, handles, caller));
    }

    /** The briefing as the caller may see it; a handler who declined the last registration no longer sees the commander. */
    private Briefing visibleTo(final Briefing briefing, final OperativeCaller caller) {
        return withVisibleCommander(briefing, handles(briefing, operativesOf(List.of(briefing)), caller), caller);
    }

    private static Briefing withVisibleCommander(
            final Briefing briefing, final boolean handles, final OperativeCaller caller) {
        return BriefingVisibility.canSeeCommander(briefing, handles, caller)
                ? briefing
                : briefing.toBuilder().commander(null).commanderName(null).build();
    }

    /**
     * {@code true} if the caller owns one of the operatives registered for the briefing. A declined registration
     * grants nothing.
     */
    private static boolean handles(
            final Briefing briefing, final Map<UUID, Operative> team, final OperativeCaller caller) {
        return briefing.getTeam().stream()
                .filter(participant -> participant.getStatus() != ParticipationStatus.DECLINED)
                .map(participant -> team.get(participant.getOperative()))
                .filter(Objects::nonNull)
                .anyMatch(operative -> caller.owns(operative.getOwner()));
    }

    /**
     * {@code true} if the caller owns an operative that took part: with a confirmed registration for the briefing (the
     * rule of the debrief use cases). The debrief only names confirmed operatives.
     */
    private static boolean handlesOperator(final Briefing briefing, final Map<UUID, Operative> operators,
                                           final OperativeCaller caller) {
        return briefing.getTeam().stream()
                .filter(participant -> participant.getStatus() == ParticipationStatus.CONFIRMED)
                .map(OperativeParticipant::getOperative)
                .map(operators::get)
                .filter(Objects::nonNull)
                .anyMatch(operator -> caller.owns(operator.getOwner()));
    }

    private Map<UUID, Operative> operativesOf(final List<Briefing> briefings) {
        return operativesOf(briefings.stream()
                .flatMap(briefing -> briefing.getTeam().stream())
                .map(OperativeParticipant::getOperative)
                .distinct()
                .toList());
    }

    private Map<UUID, Operative> operativesOf(final java.util.Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return operatives.findByIds(ids).stream().collect(Collectors.toMap(Operative::getId, Function.identity()));
    }

    /** The faction rule of a briefing: exactly one of the factions of its mission, and a known one. */
    private List<Violation> factionViolations(final Briefing briefing, final Mission mission) {
        String faction = briefing.getFaction();
        if (mission.getFactions().isEmpty()) {
            return List.of(Violation.of("faction", Violation.MISSION_WITHOUT_FACTION));
        }
        if (faction == null || faction.isBlank()) {
            return List.of();
        }
        if (!catalog.isKnownFaction(faction)) {
            return List.of(Violation.of("faction", Violation.UNKNOWN_FACTION, faction));
        }
        if (!mission.isAssignedTo(faction)) {
            return List.of(Violation.of("faction", Violation.FACTION_NOT_IN_MISSION,
                    String.join(", ", mission.getFactions().stream().sorted().toList())));
        }
        return List.of();
    }

    /**
     * The date rule of a briefing: its mission has not ended at the date of the briefing ({@link Mission#hasEndedAt}).
     * A briefing without a date is rejected by the policy.
     */
    private static List<Violation> dateViolations(final Briefing briefing, final Mission mission) {
        if (briefing.getDate() != null && mission.hasEndedAt(briefing.getDate())) {
            return List.of(Violation.of("mission", Violation.MISSION_ENDED));
        }
        return List.of();
    }

    private void validate(final Briefing briefing, final List<Violation> violations, final String historyEntry) {
        violations.addAll(HistoryEntry.violationsOf("historyEntry", historyEntry));
        if (!violations.isEmpty()) {
            throw invalid(briefing, violations.toArray(Violation[]::new));
        }
    }

    private static InvalidBriefingException invalid(final Briefing briefing, final Violation... violations) {
        log.info("Briefing not saved: data is invalid. briefing={}, errors={}", briefing.getId(), List.of(violations));
        return new InvalidBriefingException(List.of(violations));
    }

    /** The stored briefing, deleted ones included; empty for an unknown faction or another faction of the request. */
    private Optional<Briefing> stored(final String requestedFaction, final UUID id) {
        return persistence.findById(id)
                .filter(briefing -> catalog.isKnownFaction(briefing.getFaction()))
                .filter(briefing -> requestedFaction == null || requestedFaction.equals(briefing.getFaction()));
    }

    private Briefing requireActive(final String requestedFaction, final UUID id) {
        return stored(requestedFaction, id).filter(briefing -> !briefing.isDeleted())
                .orElseThrow(() -> notFound(requestedFaction, id));
    }

    private Operative requireOperative(final UUID operative) {
        return operatives.findById(operative).orElseThrow(() -> {
            log.info("Operative not found. operative={}", operative);
            return new OperativeNotFoundException(null, operative);
        });
    }

    /** A full briefing takes no new registration and no new confirmation: only confirmed registrations take places. */
    private static void requireOpenPlace(final Briefing briefing) {
        if (briefing.isFull()) {
            log.info("Briefing is full. briefing={}, maxOperatives={}, reservedPlaces={}, confirmed={}",
                    briefing.getId(), briefing.getMaxOperatives(), briefing.getReservedPlaces(),
                    briefing.confirmedCount());
            throw invalid(briefing, Violation.of("operative", Violation.BRIEFING_FULL));
        }
    }

    private static OperativeParticipant requireParticipant(final Briefing briefing, final UUID operative) {
        return briefing.participant(operative)
                .orElseThrow(() -> invalid(briefing, Violation.of("operative", Violation.NOT_A_PARTICIPANT)));
    }

    private static BriefingNotFoundException notFound(final String requestedFaction, final UUID id) {
        log.info("Briefing not found. faction={}, briefing={}", requestedFaction, id);
        return new BriefingNotFoundException(requestedFaction, id);
    }

    private void requireKnown(final String faction) {
        if (!catalog.isKnownFaction(faction)) {
            log.info("Briefings not searched: unknown faction. faction={}", faction);
            throw new UnknownFactionException(faction);
        }
    }

    /** Only the managers and the commander themself list the briefings of a commander: the commander is personal. */
    static void requireOwnCommander(final UUID commander, final OperativeCaller caller) {
        if (commander != null && !MissionVisibility.canManage(caller) && !caller.owns(commander)) {
            log.info("Search denied: the caller names another commander. caller={}", caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
    }

    private static void requireSignedIn(final OperativeCaller caller) {
        if (caller.isAnonymous()) {
            log.info("Briefings not searched: the caller is anonymous.");
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
    }

    private static void authorizeEdit(final Briefing briefing, final OperativeCaller caller) {
        if (!BriefingVisibility.canEdit(briefing, caller)) {
            log.info("Briefing change denied: neither commander nor manager. caller={}, briefing={}",
                    caller.logId(), briefing.getId());
            throw new OperativeAccessDeniedException(caller.logId(), briefing.getId());
        }
    }
}
