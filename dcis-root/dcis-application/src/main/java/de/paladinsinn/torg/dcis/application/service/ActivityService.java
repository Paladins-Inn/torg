/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import de.paladinsinn.torg.dcis.application.port.in.ActivityQuery;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.OffsetDateTime;
import java.time.chrono.ChronoLocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.stream.Collectors;

/**
 * The common list of the briefings and reports of an operative or a commander ({@link ActivityQuery}). It reads
 * through the use cases of briefings and reports, so it shows exactly what they show the caller, merges both lists,
 * and pages the result, the latest date first. The lists of one operative or commander are short, so the service reads
 * them completely.
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Slf4j
@RequiredArgsConstructor
public class ActivityService implements ActivityQuery {
    /** The page size for reading the complete lists. */
    static final int CHUNK = 100;

    /** The latest CED first (ADR-062), then the latest date; activities without one last; then by id. */
    private static final Comparator<Activity> LATEST_FIRST = Comparator
            .comparing(Activity::ced, Comparator.nullsFirst(Comparator.<ChronoLocalDate>naturalOrder()))
            .thenComparing(Activity::date, Comparator.nullsFirst(Comparator.<OffsetDateTime>naturalOrder())).reversed()
            .thenComparing(Activity::id);

    /** The earliest date first, for the calendars; then by id. The entries of a range all have a date. */
    private static final Comparator<Activity> EARLIEST_FIRST = Comparator.comparing(Activity::date)
            .thenComparing(Activity::id);

    @NonNull
    private final BriefingQuery briefings;
    @NonNull
    private final ReportQuery reports;
    @NonNull
    private final MissionPersistencePort missions;
    @NonNull
    private final UserProfilePersistencePort profiles;

    @Override
    public Page<Activity> activitiesOfOperative(
            final UUID operative, final String requestedFaction, final boolean includeDeleted,
            final PageRequest request, final OperativeCaller caller) {
        List<Activity> all = new ArrayList<>();
        all.addAll(readAll(page -> briefings.briefingsOfOperative(operative, requestedFaction, includeDeleted,
                        new PageRequest(page, CHUNK), caller)).stream()
                .map(entry -> new Activity(ActivityType.BRIEFING, entry.briefing(), entry.missionName(),
                        entry.faction(), entry.date(), entry.location(), entry.status(), entry.crossFaction(),
                        entry.success() != null ? entry.success().name() : null, entry.successText(),
                        entry.debrief() != null ? ArbitrationSubject.debrief(entry.debrief()) : null, entry.deleted(), entry.ced()))
                .toList());
        all.addAll(readAll(page -> reports.reportsOfOperative(operative, requestedFaction, includeDeleted,
                        new PageRequest(page, CHUNK), caller)).stream()
                .map(entry -> new Activity(ActivityType.REPORT, entry.report(), entry.name(), entry.faction(),
                        entry.date(), null, entry.status(), entry.crossFaction(),
                        entry.success() != null ? entry.success().name() : null, entry.successText(),
                        entry.ratingVisible() ? ArbitrationSubject.report(entry.report()) : null, entry.deleted(), entry.ced()))
                .toList());
        log.debug("Loaded activities of an operative. operative={}, total={}", operative, all.size());
        return page(all, request);
    }

    @Override
    public Page<Activity> activitiesOfCommander(
            final String faction, final UUID commander, final PageRequest request, final OperativeCaller caller) {
        return activitiesOfCommander(faction, commander, false, request, caller);
    }

    @Override
    public Page<Activity> activitiesOfCommander(
            final String faction, final UUID commander, final boolean includeDeleted, final PageRequest request,
            final OperativeCaller caller) {
        List<Activity> all = new ArrayList<>(commandedBriefings(faction, commander, includeDeleted, caller));
        all.addAll(commandedReports(faction, commander, includeDeleted, caller));
        log.debug("Loaded activities of a commander. faction={}, total={}", faction, all.size());
        return page(all, request);
    }

    @Override
    public Page<Activity> briefingsOfCommander(
            final String faction, final UUID commander, final boolean includeDeleted, final PageRequest request,
            final OperativeCaller caller) {
        List<Activity> all = commandedBriefings(faction, commander, includeDeleted, caller);
        log.debug("Loaded briefings of a commander. faction={}, total={}", faction, all.size());
        return page(all, request);
    }

    @Override
    public List<Activity> briefingsOfOperative(
            final UUID operative, final String requestedFaction, final OffsetDateTime from, final OffsetDateTime to,
            final OperativeCaller caller) {
        List<Activity> result = readAll(page -> briefings.briefingsOfOperative(operative, requestedFaction, false,
                        new PageRequest(page, CHUNK), caller)).stream()
                .filter(entry -> entry.date() != null && !entry.date().isBefore(from) && entry.date().isBefore(to))
                .map(entry -> new Activity(ActivityType.BRIEFING, entry.briefing(), entry.missionName(),
                        entry.faction(), entry.date(), entry.location(), entry.status(), entry.crossFaction(),
                        entry.success() != null ? entry.success().name() : null, entry.successText(),
                        entry.debrief() != null ? ArbitrationSubject.debrief(entry.debrief()) : null, entry.deleted(), entry.ced()))
                .sorted(EARLIEST_FIRST)
                .toList();
        log.debug("Loaded briefings of an operative in a range. operative={}, from={}, to={}, total={}", operative,
                from, to, result.size());
        return result;
    }

    @Override
    public List<Activity> briefingsOfCommander(
            final String faction, final UUID commander, final OffsetDateTime from, final OffsetDateTime to,
            final OperativeCaller caller) {
        List<Activity> result = commandedBriefings(faction, new BriefingFilter(null, commander, from, to, false),
                caller).stream().sorted(EARLIEST_FIRST).toList();
        log.debug("Loaded briefings of a commander in a range. faction={}, from={}, to={}, total={}", faction, from,
                to, result.size());
        return result;
    }

    @Override
    public Page<Activity> reportsOfCommander(
            final String faction, final UUID commander, final boolean includeDeleted, final PageRequest request,
            final OperativeCaller caller) {
        List<Activity> all = commandedReports(faction, commander, includeDeleted, caller);
        log.debug("Loaded reports of a commander. faction={}, total={}", faction, all.size());
        return page(all, request);
    }

    private List<Activity> commandedBriefings(
            final String faction, final UUID commander, final boolean includeDeleted, final OperativeCaller caller) {
        return commandedBriefings(faction, new BriefingFilter(null, commander, null, null, includeDeleted), caller);
    }

    private List<Activity> commandedBriefings(
            final String faction, final BriefingFilter filter, final OperativeCaller caller) {
        requireSignedIn(caller);
        List<Briefing> commanded = readAll(page -> briefings.search(faction, filter, new PageRequest(page, CHUNK),
                caller));
        Map<UUID, Mission> missionsById = missions.findByIds(
                        commanded.stream().map(Briefing::getMission).distinct().toList()).stream()
                .collect(Collectors.toMap(Mission::getId, Function.identity()));
        return commanded.stream().map(briefing -> {
            Mission mission = missionsById.get(briefing.getMission());
            return new Activity(ActivityType.BRIEFING, briefing.getId(), mission != null ? mission.getName() : null,
                    briefing.getFaction(), briefing.getDate(), briefing.getLocation(), null, false, null,
                    briefing.getDeleted(), briefing.getCed());
        }).toList();
    }

    private List<Activity> commandedReports(
            final String faction, final UUID commander, final boolean includeDeleted, final OperativeCaller caller) {
        requireSignedIn(caller);
        return readAll(page -> reports.search(faction, new ReportFilter(commander, null, null, includeDeleted),
                new PageRequest(page, CHUNK), caller)).stream()
                .map(report -> new Activity(ActivityType.REPORT, report.getId(), report.getName(),
                        report.getFaction(), report.getDate(), null, null, false,
                        report.getSuccess() != null ? report.getSuccess().name() : null, report.getDeleted(), report.getCed()))
                .toList();
    }

    private static void requireSignedIn(final OperativeCaller caller) {
        if (caller.isAnonymous()) {
            log.info("Activities not listed: the caller is anonymous.");
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
    }

    @Override
    public Optional<String> commanderName(final UUID commander, final OperativeCaller caller) {
        if (caller.isAnonymous()) {
            log.info("Commander not named: the caller is anonymous.");
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        BriefingService.requireOwnCommander(commander, caller);
        return profiles.findById(commander).map(UserProfile::getName);
    }

    /** Reads all pages of a list. */
    static <T> List<T> readAll(final IntFunction<Page<T>> source) {
        List<T> result = new ArrayList<>();
        Page<T> page;
        int number = 0;
        do {
            page = source.apply(number++);
            result.addAll(page.content());
        } while (number < page.totalPages());
        return result;
    }

    private static Page<Activity> page(final List<Activity> all, final PageRequest request) {
        List<Activity> sorted = all.stream().sorted(LATEST_FIRST).toList();
        int from = (int) Math.min((long) request.page() * request.size(), sorted.size());
        int to = Math.min(from + request.size(), sorted.size());
        return new Page<>(sorted.subList(from, to), request.page(), request.size(), sorted.size());
    }
}
