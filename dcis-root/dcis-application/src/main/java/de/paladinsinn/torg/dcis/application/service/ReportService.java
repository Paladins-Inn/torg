/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.application.port.in.BriefingVisibility;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidReportException;
import de.paladinsinn.torg.dcis.application.port.in.MissionVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeReport;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.application.port.in.ProfileName;
import de.paladinsinn.torg.dcis.application.port.in.RegistrationView;
import de.paladinsinn.torg.dcis.application.port.in.ReportCommand;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.application.port.in.ReportNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
import de.paladinsinn.torg.dcis.application.port.in.ReportVisibility;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.NoteToOperativesPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ReportPersistencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.ReportEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.ReportPolicy;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Use cases for reading and changing reports, the registrations of operatives, and their debriefs
 * ({@link ReportVisibility}). A report belongs to exactly one faction (tenant, ADR-043). Every change, also of a
 * registration or of the debrief of an operative, writes its history entry after the commit of the change
 * (ADR-053).
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Slf4j
@RequiredArgsConstructor
public class ReportService implements ReportQuery, ReportCommand {
    @NonNull
    private final ReportPersistencePort persistence;
    @NonNull
    private final NoteToOperativesPersistencePort notes;
    @NonNull
    private final OperativePersistencePort operatives;
    @NonNull
    private final CatalogReferencePort catalog;
    @NonNull
    private final ReportPolicy policy;
    /** The domain events of the changes; their listeners write the history (ADR-053) and send them (ADR-003). */
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;
    /** The rules of the title image (ADR-042). */
    @NonNull
    private final TitleImages titleImages;

    /** The current CED of the campaign, the preset of a new object (ADR-062). */
    @NonNull
    private final Supplier<LocalDate> campaignCed;
    /** The participation restrictions of the gaming sessions (ADR-056, ADR-060). */
    @NonNull
    private final ParticipationRestrictions restrictions;

    /**
     * The use cases without participation restrictions.
     *
     * @param persistence the persistence of the reports.
     * @param notes       the persistence of the notes to operatives.
     * @param operatives  the persistence of the operatives.
     * @param catalog     the known factions.
     * @param policy      the rules of a report.
     * @param events      the publisher of the domain events.
     * @param clock       the clock.
     * @param titleImages the rules of the title image.
     * @param campaignCed the current CED of the campaign.
     */
    // Explicit constructor: the restrictions are optional.
    @SuppressWarnings("java:S107") // the collaborators of the use cases; a parameter object would only repeat them
    public ReportService(final ReportPersistencePort persistence, final NoteToOperativesPersistencePort notes,
                         final OperativePersistencePort operatives, final CatalogReferencePort catalog,
                         final ReportPolicy policy, final DcisEventPort events, final Clock clock,
                         final TitleImages titleImages, final Supplier<LocalDate> campaignCed) {
        this(persistence, notes, operatives, catalog, policy, events, clock, titleImages, campaignCed,
                ParticipationRestrictions.NONE);
    }

    // ---- reading ----

    @Override
    public Optional<Report> findByIdForRequest(
            final UUID id, final String requestedFaction, final boolean includeDeleted, final OperativeCaller caller) {
        boolean deleted = DeletedEntries.require(includeDeleted, caller, id);
        Optional<Report> result = stored(requestedFaction, id)
                .filter(report -> deleted || !report.isDeleted())
                .filter(report -> ReportVisibility.canRead(report, handles(report, operativesOf(List.of(report)),
                        caller), caller));
        log.debug("Resolved report of the request. report={}, requestedFaction={}, found={}",
                id, requestedFaction, result.isPresent());
        return result;
    }

    @Override
    public Page<Report> search(
            final String faction, final ReportFilter filter, final PageRequest request, final OperativeCaller caller) {
        if (caller.isAnonymous()) {
            log.info("Reports not searched: the caller is anonymous.");
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        if (!catalog.isKnownFaction(faction)) {
            log.info("Reports not searched: unknown faction. faction={}", faction);
            throw new UnknownFactionException(faction);
        }
        DeletedEntries.requireOwnOrManager(filter.includeDeleted(), caller);
        BriefingService.requireOwnCommander(filter.commander(), caller);
        UUID viewer = MissionVisibility.canManage(caller) ? null : caller.viewer();
        Page<Report> result = persistence.search(faction, filter, viewer, request);
        log.debug("Searched reports. faction={}, viewer={}, page={}/{}, total={}",
                faction, viewer, result.page(), result.totalPages(), result.totalElements());
        // The narrow list view of a deleted report for its commander (exception of ADR-007): no team, no note.
        return result.map(report -> viewer != null && report.isDeleted()
                ? report.toBuilder().clearTeam().note(null).build()
                : report);
    }

    @Override
    public Page<OperativeReport> reportsOfOperative(
            final UUID operative, final String requestedFaction, final boolean includeDeleted,
            final PageRequest request, final OperativeCaller caller) {
        Operative owner = operatives.findById(operative)
                .filter(found -> catalog.isKnownFaction(found.getFaction()))
                .filter(found -> requestedFaction == null || requestedFaction.equals(found.getFaction()))
                .orElseThrow(() -> new OperativeNotFoundException(requestedFaction, operative));
        boolean deleted = DeletedEntries.require(includeDeleted, caller, operative);
        if (caller.isAnonymous()) {
            log.debug("Reports of an operative are not shown to anonymous callers. operative={}", operative);
            return new Page<>(List.of(), request.page(), request.size(), 0);
        }

        boolean ownsOperative = caller.owns(owner.getOwner());
        UUID viewer = MissionVisibility.canManage(caller) || caller.owns(owner.getOwner()) ? null : caller.viewer();
        Page<Report> page = persistence.findByParticipant(operative, deleted, viewer, request);
        log.debug("Loaded reports of an operative. operative={}, viewer={}, total={}",
                operative, viewer, page.totalElements());
        return page.map(report -> {
            Optional<OperativeReportDebrief> member = report.member(operative);
            // The personal rating of a confirmed operative only for the commander, the managers, and the handler
            // (canReadRating), as on the page of the report.
            Optional<OperativeReportDebrief> rating = member
                    .filter(found -> found.getStatus() == ParticipationStatus.CONFIRMED)
                    .filter(found -> ReportVisibility.canReadRating(report, ownsOperative, caller));
            return new OperativeReport(report.getId(), report.getName(), report.getFaction(), report.getDate(),
                    report.getSuccess(), member.map(OperativeReportDebrief::getStatus).orElse(null),
                    !owner.getFaction().equals(report.getFaction()),
                    rating.map(OperativeReportDebrief::getSuccess).orElse(null),
                    rating.map(OperativeReportDebrief::getDescription).orElse(null), rating.isPresent(),
                    report.getDeleted(), report.getCed());
        });
    }

    @Override
    public List<ParticipantTile> participants(
            final UUID report, final String requestedFaction, final OperativeCaller caller) {
        return participants(report, requestedFaction, false, caller);
    }

    @Override
    public List<ParticipantTile> participants(
            final UUID report, final String requestedFaction, final boolean includeDeleted,
            final OperativeCaller caller) {
        Report found = findByIdForRequest(report, requestedFaction, includeDeleted, caller)
                .orElseThrow(() -> notFound(requestedFaction, report));
        Map<UUID, Operative> team = operativesOf(List.of(found));
        return found.getTeam().stream()
                .filter(member -> team.containsKey(member.getOperative()))
                .map(member -> BriefingService.tile(team.get(member.getOperative()), member.getStatus(),
                        found.getFaction()))
                .toList();
    }

    @Override
    public Optional<NoteToOperatives> noteOfReport(
            final UUID report, final String requestedFaction, final OperativeCaller caller) {
        return noteOfReport(report, requestedFaction, false, caller);
    }

    @Override
    public Optional<NoteToOperatives> noteOfReport(
            final UUID report, final String requestedFaction, final boolean includeDeleted,
            final OperativeCaller caller) {
        return findByIdForRequest(report, requestedFaction, includeDeleted, caller)
                .map(Report::getNote)
                .flatMap(notes::findById)
                .filter(note -> !note.isDeleted())
                .flatMap(note -> NoteToOperativesService.visible(note, caller, operatives, clock));
    }

    @Override
    public Optional<RegistrationView> findForRegistration(
            final UUID report, final String requestedFaction, final OperativeCaller caller) {
        if (caller.isAnonymous()) {
            return Optional.empty();
        }
        return stored(requestedFaction, report)
                .filter(found -> !found.isDeleted())
                .filter(found -> ReportVisibility.canEdit(found, caller) || hasActiveOperative(caller))
                .map(found -> new RegistrationView(ActivityType.REPORT, found.getId(), found.getName(),
                        found.getFaction(), found.getDate(), null,
                        ReportVisibility.canRead(found, handles(found, operativesOf(List.of(found)), caller), caller)
                                && found.getCommander() != null
                                ? new ProfileName(found.getCommander(), found.getCommanderName()) : null, found.getCed()));
    }

    @Override
    public boolean mayRegister(
            final String requestedFaction, final UUID report, final UUID operative, final OperativeCaller caller) {
        Optional<Report> found = stored(requestedFaction, report).filter(stored -> !stored.isDeleted());
        Optional<Operative> registrant = operatives.findById(operative);
        if (found.isEmpty() || registrant.isEmpty() || registrant.get().isRetired()) {
            return false;
        }
        Optional<OperativeReportDebrief> existing = found.get().member(operative);
        return ReportVisibility.canRegister(found.get(), registrant.get(), caller)
                && (existing.isEmpty() || (ReportVisibility.canLiftDecline(found.get(), caller)
                        && existing.get().getStatus() == ParticipationStatus.DECLINED))
                && !restricted(found.get(), registrant.get());
    }

    @Override
    public Set<UUID> awaitingOwnerConsent(
            final UUID report, final String requestedFaction, final OperativeCaller caller) {
        Optional<Report> found = stored(requestedFaction, report).filter(stored -> !stored.isDeleted());
        if (found.isEmpty() || caller.isAnonymous()) {
            return Set.of();
        }
        List<UUID> waiting = found.get().getTeam().stream()
                .filter(member -> member.getStatus() == ParticipationStatus.TENTATIVE && !member.isOwnerConsent())
                .map(OperativeReportDebrief::getOperative)
                .toList();
        if (waiting.isEmpty()) {
            return Set.of();
        }
        Set<UUID> result = operatives.findByIds(waiting).stream()
                .filter(operative -> caller.owns(operative.getOwner()))
                .map(Operative::getId)
                .collect(Collectors.toSet());
        log.debug("Listed the registrations that wait for the owner. report={}, count={}", report, result.size());
        return result;
    }

    /** {@code true} if the caller owns an operative that is not retired. */
    private boolean hasActiveOperative(final OperativeCaller caller) {
        return operatives.findByOwner(caller.viewer()).stream()
                .anyMatch(operative -> !operative.isRetired() && caller.owns(operative.getOwner()));
    }

    // ---- changing ----

    @Override
    public Report create(final Report report, final String historyEntry, final OperativeCaller caller) {
        log.debug("Creating report. faction={}, caller={}", report.getFaction(), caller.logId());
        if (!BriefingVisibility.canCreate(caller)) {
            log.info("Report not created: the caller is no commander. caller={}", caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), report.getId());
        }

        if (caller.profileId() == null) {
            // The commander of a report is a user profile (ADR-056); a caller without one cannot hand in a report.
            log.info("Report not created: the caller has no user profile.");
            throw new OperativeAccessDeniedException(caller.logId(), report.getId());
        }

        Report toSave = report.asNew(caller.profileId(), clock).withCedOr(campaignCed.get());
        validate(toSave, historyEntry, caller, null);
        Report result = persistence.save(toSave);
        publish(DcisChange.CREATED, result, HistoryOwner.of(toSave), HistoryAction.CREATED, historyEntry, caller);
        log.info("Report created. report={}, faction={}, caller={}", result.getId(), result.getFaction(),
                caller.logId());
        return result;
    }

    @Override
    public Report update(
            final String requestedFaction, final UUID id, final Report changes, final String historyEntry,
            final OperativeCaller caller) {
        log.debug("Changing report. report={}, caller={}", id, caller.logId());
        Report stored = requireActive(requestedFaction, id);
        authorizeEdit(stored, caller);

        Report toSave = withTentativeMismatches(stored, stored.withDetailsOf(changes, clock));
        validate(toSave, historyEntry, caller, stored.getImageUrl());
        Report result = persistence.save(toSave);
        publish(DcisChange.UPDATED, result, HistoryOwner.of(toSave), HistoryAction.MODIFIED, historyEntry, caller);
        // The image belongs to the commander or to the caller (checked when it was attached); it goes only if no data
        // object uses it anymore, so the portrait or another title image of the commander is never deleted here.
        titleImages.dropReplaced(stored.getImageUrl(), toSave.getImageUrl(), stored.getCommander(),
                caller.profileId());
        log.info("Report changed. report={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public void delete(final String requestedFaction, final UUID id, final OperativeCaller caller) {
        log.debug("Deleting report. report={}, caller={}", id, caller.logId());
        Optional<Report> stored = stored(requestedFaction, id);
        if (stored.isEmpty()) {
            log.info("Report not deleted: not found. report={}", id);
            return;
        }
        authorizeEdit(stored.get(), caller);
        if (stored.get().isDeleted()) {
            return;
        }

        Report saved = persistence.save(stored.get().delete(clock));
        publish(DcisChange.DELETED, saved, HistoryOwner.of(stored.get()), HistoryAction.DELETED, null, caller);
        log.info("Report deleted. report={}, caller={}", id, caller.logId());
    }

    @Override
    public Report restore(final String requestedFaction, final UUID id, final OperativeCaller caller) {
        log.debug("Restoring report. report={}, caller={}", id, caller.logId());
        Report stored = stored(requestedFaction, id).orElseThrow(() -> notFound(requestedFaction, id));
        authorizeEdit(stored, caller);
        if (!stored.isDeleted()) {
            return stored;
        }

        Report result = persistence.save(stored.restore(clock));
        publish(DcisChange.UPDATED, result, HistoryOwner.of(stored), HistoryAction.RESTORED, null, caller);
        log.info("Report restored. report={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public Report register(
            final String requestedFaction, final UUID report, final UUID operative, final OperativeCaller caller) {
        log.debug("Registering operative for a report. report={}, operative={}, caller={}",
                report, operative, caller.logId());
        Report stored = requireActive(requestedFaction, report);
        Operative registrant = requireOperative(operative);
        if (!ReportVisibility.canRegister(stored, registrant, caller)) {
            log.info("Registration denied: not the handler of the operative. caller={}, operative={}",
                    caller.logId(), operative);
            throw new OperativeAccessDeniedException(caller.logId(), operative);
        }
        if (registrant.isRetired()) {
            throw invalid(stored, Violation.of("operative", Violation.RETIRED));
        }

        Optional<OperativeReportDebrief> existing = stored.member(operative);
        if (existing.filter(member -> member.getStatus() != ParticipationStatus.DECLINED).isPresent()) {
            log.debug("Operative is registered already. report={}, operative={}", report, operative);
            return forCaller(stored, operative, caller);
        }
        if (existing.isPresent() && !ReportVisibility.canLiftDecline(stored, caller)) {
            // Only the commander, JUDGE, or ADMIN lift a decline; an orga does not.
            throw invalid(stored, Violation.of("operative", Violation.REGISTRATION_BLOCKED));
        }
        requireUnrestricted(stored, registrant, caller);

        // Whoever registers gives the consent of the own side. Across factions the commander consents only with the
        // acknowledgement of the mismatch, which only the confirmation asks for.
        boolean crossFaction = !registrant.getFaction().equals(stored.getFaction());
        OperativeReportDebrief registration = OperativeReportDebrief.registered(operative,
                caller.owns(registrant.getOwner()), stored.isCommandedBy(caller.profileId()) && !crossFaction);
        return forCaller(change(stored, registration, HistoryAction.REGISTERED, caller), operative,
                caller);
    }

    @Override
    public Report confirm(
            final String requestedFaction, final UUID report, final UUID operative,
            final boolean factionMismatchAcknowledged, final boolean expectedDeclined,
            final OperativeCaller caller) {
        log.debug("Confirming report registration. report={}, operative={}, caller={}",
                report, operative, caller.logId());
        Report stored = requirePartyOrReader(requestedFaction, report, operative, caller);
        OperativeReportDebrief member = requireMember(stored, operative);
        Operative registrant = requireOperative(operative);
        boolean crossFaction = !registrant.getFaction().equals(stored.getFaction());
        boolean owns = caller.owns(registrant.getOwner());
        boolean commands = stored.isCommandedBy(caller.profileId());
        boolean confirmed = member.getStatus() == ParticipationStatus.CONFIRMED;
        boolean declined = member.getStatus() == ParticipationStatus.DECLINED;
        boolean party = BriefingVisibility.confirmsAlways(caller) || owns || commands;
        if (declined && owns && !commands && !BriefingVisibility.confirmsAlways(caller)) {
            // Only the commander, JUDGE, or ADMIN lift a decline; the owner can not confirm it away.
            throw invalid(stored, Violation.of("operative", Violation.REGISTRATION_BLOCKED));
        }
        if (!ReportVisibility.canConfirm(stored, member, owns, caller) && !(confirmed && party)) {
            log.info("Confirmation denied. caller={}, report={}, operative={}, crossFaction={}",
                    caller.logId(), report, operative, crossFaction);
            throw new OperativeAccessDeniedException(caller.logId(), report);
        }
        if (confirmed) {
            // Nothing to confirm: a confirmed registration needs no acknowledgement again.
            return forCaller(stored, operative, caller);
        }
        if (declined != expectedDeclined) {
            // Nobody lifts a decline without having seen it.
            log.info("Registration not confirmed: the status changed. report={}, operative={}", report, operative);
            throw new ConcurrentChangeException(HistoryOwnerType.REPORT, report);
        }
        if (crossFaction && !factionMismatchAcknowledged) {
            throw invalid(stored, Violation.of("operative", Violation.FACTION_MISMATCH,
                    registrant.getFaction(), stored.getFaction()));
        }
        // A restriction added after the registration keeps the operative out as well.
        requireUnrestricted(stored, registrant, caller);

        // A lifted decline starts without consents: a consent of an old row never completes the confirmation.
        OperativeReportDebrief base = declined ? member.declined() : member;
        OperativeReportDebrief consented = BriefingVisibility.confirmsAlways(caller) ? base.confirmed()
                : base.withConsent(owns, commands);
        return forCaller(change(stored, consented, consented.getStatus() == ParticipationStatus.CONFIRMED
                ? HistoryAction.CONFIRMED : HistoryAction.APPROVED, caller), operative, caller);
    }

    @Override
    public Report decline(
            final String requestedFaction, final UUID report, final UUID operative, final OperativeCaller caller) {
        log.debug("Declining report registration. report={}, operative={}, caller={}",
                report, operative, caller.logId());
        Report stored = requirePartyOrReader(requestedFaction, report, operative, caller);
        OperativeReportDebrief member = requireMember(stored, operative);
        Operative registrant = requireOperative(operative);
        if (!ReportVisibility.canDecline(stored, member, caller.owns(registrant.getOwner()), caller)) {
            log.info("Decline denied. caller={}, report={}, operative={}", caller.logId(), report, operative);
            throw new OperativeAccessDeniedException(caller.logId(), report);
        }
        if (member.getStatus() == ParticipationStatus.DECLINED) {
            return forCaller(stored, operative, caller);
        }

        // A declined operative is no operator of the report, so its debrief goes with the confirmation.
        // The decline takes back both consents.
        return forCaller(change(stored, member.declined().withDebrief(null, null),
                HistoryAction.DECLINED, caller), operative, caller);
    }

    @Override
    public Report unregister(
            final String requestedFaction, final UUID report, final UUID operative, final OperativeCaller caller) {
        log.debug("Removing report registration. report={}, operative={}, caller={}",
                report, operative, caller.logId());
        Report stored = requireActive(requestedFaction, report);
        OperativeReportDebrief member = requireMember(stored, operative);
        Operative registrant = requireOperative(operative);
        if (!ReportVisibility.canRegister(stored, registrant, caller)) {
            log.info("Removal denied: not the handler of the operative. caller={}, operative={}",
                    caller.logId(), operative);
            throw new OperativeAccessDeniedException(caller.logId(), operative);
        }
        if (member.getStatus() == ParticipationStatus.DECLINED && !ReportVisibility.canLiftDecline(stored, caller)) {
            throw invalid(stored, Violation.of("operative", Violation.REGISTRATION_BLOCKED));
        }

        Report result = persistence.save(stored.withoutMember(operative, clock));
        publishRegistration(result, HistoryEntries.registration(HistoryOwner.of(stored), HistoryAction.UNREGISTERED,
                operative, caller.profileId()), caller);
        log.info("Report registration removed. report={}, operative={}, caller={}", report, operative, caller.logId());
        return forCaller(result, operative, caller);
    }

    @Override
    public Report debrief(
            final String requestedFaction, final UUID report, final UUID operative, final String description,
            final OutcomeLevel success, final OperativeCaller caller) {
        log.debug("Debriefing operative of a report. report={}, operative={}, caller={}",
                report, operative, caller.logId());
        Report stored = requireActive(requestedFaction, report);
        authorizeEdit(stored, caller);
        OperativeReportDebrief member = requireMember(stored, operative);

        String field = "team[" + operative + "]";
        List<Violation> violations = new ArrayList<>();
        if (member.getStatus() != ParticipationStatus.CONFIRMED) {
            violations.add(Violation.of(field + ".operative", Violation.NOT_A_PARTICIPANT));
        }
        if (description == null || description.isBlank()) {
            violations.add(Violation.of(field + ".description", Violation.REQUIRED));
        }
        if (success == null) {
            violations.add(Violation.of(field + ".success", Violation.REQUIRED));
        }
        if (!violations.isEmpty()) {
            throw invalid(stored, violations.toArray(Violation[]::new));
        }

        Report toSave = stored.withMember(member.withDebrief(description.strip(), success), clock);
        List<Violation> rules = policy.violationsOf(toSave);
        if (!rules.isEmpty()) {
            throw invalid(stored, rules.toArray(Violation[]::new));
        }
        Report result = persistence.save(toSave);
        publishRegistration(result, List.of(HistoryEntries.participation(HistoryOwner.of(stored),
                HistoryAction.DEBRIEFED, operative)), caller);
        log.info("Operative of a report debriefed. report={}, operative={}, caller={}",
                report, operative, caller.logId());
        return result;
    }

    // ---- helpers ----

    /**
     * Refuses the operative if a participation restriction keeps its handler out of the session (ADR-056, ADR-060).
     * The answer and the log name no cause and no other user.
     */
    private void requireUnrestricted(final Report report, final Operative operative, final OperativeCaller caller) {
        if (restricted(report, operative)) {
            log.info("Registration refused: a participation restriction applies. report={}, operative={}, caller={}",
                    report.getId(), operative.getId(), caller.logId());
            throw invalid(report, Violation.of("operative", Violation.PARTICIPATION_BLOCKED));
        }
    }

    /**
     * Whether a restriction keeps the handler of the operative out of the session of the report: its participants are
     * the commander and the handlers of the operatives with a confirmed registration. A report has no handler blocks.
     */
    private boolean restricted(final Report report, final Operative operative) {
        if (restrictions == ParticipationRestrictions.NONE) {
            return false;
        }
        Map<UUID, Operative> team = operativesOf(List.of(report));
        List<UUID> participants = new ArrayList<>();
        participants.add(report.getCommander());
        report.getTeam().stream()
                .filter(member -> member.getStatus() == ParticipationStatus.CONFIRMED)
                .map(member -> team.get(member.getOperative()))
                .filter(Objects::nonNull)
                .map(Operative::getOwner)
                .forEach(participants::add);
        return restrictions.session(null, participants).blocks(operative.getOwner());
    }

    /**
     * The report as the caller may see it after a change of a registration: a caller who may not read the report gets
     * only its id, version, and faction, and the entry of the operative, if there is one.
     */
    private Report forCaller(final Report report, final UUID operative, final OperativeCaller caller) {
        if (ReportVisibility.canRead(report, handles(report, operativesOf(List.of(report)), caller), caller)) {
            return report;
        }
        Report.ReportBuilder reduced = Report.builder().id(report.getId()).version(report.getVersion())
                .faction(report.getFaction());
        report.member(operative).ifPresent(reduced::member);
        return reduced.build();
    }

    private Report change(final Report stored, final OperativeReportDebrief member,
                          final HistoryAction action, final OperativeCaller caller) {
        Report result = persistence.save(stored.withMember(member, clock));
        publishRegistration(result, HistoryEntries.registration(HistoryOwner.of(stored), action, member.getOperative(),
                caller.profileId()), caller);
        log.info("Report registration changed. report={}, operative={}, status={}, caller={}",
                stored.getId(), member.getOperative(), member.getStatus(), caller.logId());
        return result;
    }

    /** Publishes the domain event of a change; the history entry comes from it (ADR-053). */
    private void publish(
            final DcisChange change, final Report changed, final HistoryOwner owner, final HistoryAction action,
            final String text, final OperativeCaller caller) {
        events.publish(new ReportEvent(change, changed, EventHistory.of(caller.profileId(), text,
                HistoryEntries.change(owner, action))));
    }

    /**
     * Publishes the domain event of a change of the team; its listener writes the given entries in this transaction
     * (ADR-053).
     */
    private void publishRegistration(
            final Report saved, final List<EventHistoryEntry> entries, final OperativeCaller caller) {
        events.publish(new ReportEvent(DcisChange.REGISTRATION_CHANGED, saved,
                new EventHistory(caller.profileId(), null, entries)));
    }

    /**
     * A change of the faction must not bypass the faction rule: the confirmed registrations of operatives of another
     * faction than the new one become tentative again without the consent of the commander, so the commander (or
     * {@code JUDGE} or {@code ADMIN}) confirms them anew; the consent of the owner and the debriefs stay.
     *
     * <p>Only confirmed mismatching registrations lose the consent of the commander. The consents of tentative and
     * declined registrations stay, by decision of the user (2026-12-23): an owner can therefore still complete a
     * registration of another faction whose commander consent was given before the change.</p>
     */
    private Report withTentativeMismatches(final Report stored, final Report changed) {
        if (Objects.equals(stored.getFaction(), changed.getFaction())) {
            return changed;
        }
        Map<UUID, Operative> team = operativesOf(List.of(changed));
        Report result = changed;
        for (OperativeReportDebrief member : changed.getTeam()) {
            Operative operative = team.get(member.getOperative());
            // Only confirmed registrations are reset: the consents of tentative and declined registrations stay after a
            // change of the faction, by decision of the user (2026-12-23).
            if (member.getStatus() == ParticipationStatus.CONFIRMED && operative != null
                    && !operative.getFaction().equals(changed.getFaction())) {
                log.info("Confirmation reset by a change of the faction. report={}, operative={}",
                        changed.getId(), member.getOperative());
                result = result.withMember(member.withoutCommanderConsent(), clock);
            }
        }
        return result;
    }

    /**
     * {@code true} if the caller owns an operative with a confirmed registration for the report. A handler registers
     * without reading the report, so a tentative or a declined registration grants nothing.
     */
    private static boolean handles(final Report report, final Map<UUID, Operative> team,
                                   final OperativeCaller caller) {
        return report.getTeam().stream()
                .filter(member -> member.getStatus() == ParticipationStatus.CONFIRMED)
                .map(member -> team.get(member.getOperative()))
                .filter(Objects::nonNull)
                .anyMatch(operative -> caller.owns(operative.getOwner()));
    }

    private Map<UUID, Operative> operativesOf(final List<Report> reports) {
        List<UUID> ids = reports.stream()
                .flatMap(report -> report.getTeam().stream())
                .map(OperativeReportDebrief::getOperative)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return operatives.findByIds(ids).stream().collect(Collectors.toMap(Operative::getId, Function.identity()));
    }

    private void validate(final Report report, final String historyEntry, final OperativeCaller caller,
                          final String imageBefore) {
        List<Violation> violations = new ArrayList<>(policy.violationsOf(report));
        // A newly attached upload belongs to the caller or to the commander of the report (ADR-042).
        violations.addAll(titleImages.violationsOfAttached(imageBefore, report.getImageUrl(),
                caller.profileId(), report.getCommander()));
        String faction = report.getFaction();
        if (faction != null && !faction.isBlank() && !catalog.isKnownFaction(faction)) {
            violations.add(Violation.of("faction", Violation.UNKNOWN_FACTION, faction));
        }
        if (report.getNote() != null) {
            // The note must be active and visible to the commander, and the report must belong to one of its factions.
            Optional<NoteToOperatives> note = notes.findById(report.getNote())
                    .filter(found -> !found.isDeleted())
                    .flatMap(found -> NoteToOperativesService.visible(found, caller, operatives, clock));
            if (note.isEmpty()) {
                violations.add(Violation.of("note", Violation.UNKNOWN_NOTE));
            } else {
                if (faction != null && !faction.isBlank() && !note.get().isAssignedTo(faction)) {
                    violations.add(Violation.of("faction", Violation.FACTION_NOT_IN_NOTE,
                            String.join(", ", note.get().getFactions().stream().sorted().toList())));
                }
                // The report answers only a note that is active on the day of the report (NoteToOperatives#isActiveOn).
                if (report.getDate() != null && !note.get().isActiveOn(report.getDate())) {
                    violations.add(Violation.of("note", Violation.NOTE_NOT_ACTIVE));
                }
            }
        }
        violations.addAll(HistoryEntry.violationsOf("historyEntry", historyEntry));
        if (!violations.isEmpty()) {
            throw invalid(report, violations.toArray(Violation[]::new));
        }
    }

    private static InvalidReportException invalid(final Report report, final Violation... violations) {
        log.info("Report not saved: data is invalid. report={}, errors={}", report.getId(), List.of(violations));
        return new InvalidReportException(List.of(violations));
    }

    /** The stored report, deleted ones included; empty for an unknown faction or another faction of the request. */
    private Optional<Report> stored(final String requestedFaction, final UUID id) {
        return persistence.findById(id)
                .filter(report -> catalog.isKnownFaction(report.getFaction()))
                .filter(report -> requestedFaction == null || requestedFaction.equals(report.getFaction()));
    }

    private Report requireActive(final String requestedFaction, final UUID id) {
        return stored(requestedFaction, id).filter(report -> !report.isDeleted())
                .orElseThrow(() -> notFound(requestedFaction, id));
    }

    private Operative requireOperative(final UUID operative) {
        return operatives.findById(operative).orElseThrow(() -> {
            log.info("Operative not found. operative={}", operative);
            return new OperativeNotFoundException(null, operative);
        });
    }

    private static OperativeReportDebrief requireMember(final Report report, final UUID operative) {
        return report.member(operative)
                .orElseThrow(() -> invalid(report, Violation.of("operative", Violation.NOT_A_PARTICIPANT)));
    }

    /**
     * The active report for a confirmation or a decline. The owner confirms without reading the report, so the use
     * case runs without read access; a caller who may not read the report and is no party of the registration (neither
     * its commander, nor the owner of the operative, nor {@code JUDGE} or {@code ADMIN}) gets the answer of a missing
     * report, so the report does not reveal that it exists.
     */
    private Report requirePartyOrReader(final String requestedFaction, final UUID report, final UUID operative,
                                        final OperativeCaller caller) {
        Report stored = requireActive(requestedFaction, report);
        // The commander and the managers (JUDGE and ADMIN among them) read the report anyway.
        if (ReportVisibility.canEdit(stored, caller)) {
            return stored;
        }
        boolean ownsOperative = stored.member(operative)
                .flatMap(member -> operatives.findById(member.getOperative()))
                .filter(found -> caller.owns(found.getOwner()))
                .isPresent();
        if (ownsOperative || ReportVisibility.canRead(stored, handles(stored, operativesOf(List.of(stored)), caller),
                caller)) {
            return stored;
        }
        log.info("Registration change of a report that the caller may not see. report={}, caller={}",
                report, caller.logId());
        throw notFound(requestedFaction, report);
    }

    private static ReportNotFoundException notFound(final String requestedFaction, final UUID id) {
        log.info("Report not found. faction={}, report={}", requestedFaction, id);
        return new ReportNotFoundException(requestedFaction, id);
    }

    private static void authorizeEdit(final Report report, final OperativeCaller caller) {
        if (!ReportVisibility.canEdit(report, caller)) {
            log.info("Report change denied: neither commander nor manager. caller={}, report={}",
                    caller.logId(), report.getId());
            throw new OperativeAccessDeniedException(caller.logId(), report.getId());
        }
    }
}
