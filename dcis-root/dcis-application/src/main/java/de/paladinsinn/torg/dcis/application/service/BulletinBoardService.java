/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.in.BriefingTeaser;
import de.paladinsinn.torg.dcis.application.port.in.BulletinBoardQuery;
import de.paladinsinn.torg.dcis.application.port.in.NoteTeaser;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.NoteToOperativesPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Use cases of the public bulletin board of a faction ({@link BulletinBoardQuery}): the active notes to operatives and
 * the briefings with open places. The board is public, so it denies no caller; it reads only published data and
 * returns teasers without internal or personal data. Only the location of a briefing depends on the caller: anonymous
 * visitors do not see it.
 *
 * @author klenkes74
 * @since 2.1.1
 */
@Slf4j
@RequiredArgsConstructor
public class BulletinBoardService implements BulletinBoardQuery {
    @NonNull
    private final NoteToOperativesPersistencePort notes;
    @NonNull
    private final BriefingPersistencePort briefings;
    @NonNull
    private final MissionPersistencePort missions;
    @NonNull
    private final CatalogReferencePort catalog;
    @NonNull
    private final Clock clock;

    @Override
    public List<NoteTeaser> activeNotes(final String faction, final OffsetDateTime at) {
        requireKnown(faction);
        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime day = at == null ? now : at;
        List<NoteTeaser> result = SelectableEntries.of(
                        request -> notes.search(faction, NoteToOperativesFilter.all(), now, request),
                        note -> note.isActiveOn(day)).stream()
                .map(BulletinBoardService::teaser)
                .toList();
        log.debug("Listed active notes of the bulletin board. faction={}, day={}, found={}", faction, day,
                result.size());
        return result;
    }

    @Override
    public Page<BriefingTeaser> openBriefings(
            final String faction, final OffsetDateTime from, final PageRequest request, final OperativeCaller caller) {
        requireKnown(faction);
        OffsetDateTime now = OffsetDateTime.now(clock);
        // The board shows no briefings of the past, whatever time the caller asks for.
        OffsetDateTime earliest = from == null || from.isBefore(now) ? now : from;
        // The location of a gaming table is no public data: anonymous visitors see the teaser without it.
        boolean location = !caller.isAnonymous();
        Page<Briefing> page = briefings.searchOfPublishedMissions(
                faction, BriefingFilter.withOpenPlacesFrom(earliest), request);
        Map<UUID, String> missionNames = page.content().isEmpty() ? Map.of()
                : missions.findByIds(page.content().stream().map(Briefing::getMission).distinct().toList()).stream()
                        .collect(Collectors.toMap(Mission::getId, Mission::getName));
        log.debug("Searched open briefings of the bulletin board. faction={}, from={}, page={}/{}, total={}",
                faction, earliest, page.page(), page.totalPages(), page.totalElements());
        return page.map(briefing -> new BriefingTeaser(briefing.getId(), missionNames.get(briefing.getMission()),
                briefing.getDate(), location ? briefing.getLocation() : null, briefing.openPlaces(), briefing.getCed()));
    }

    private static NoteTeaser teaser(final NoteToOperatives note) {
        return new NoteTeaser(note.getId(), note.getName(), note.getStart(), note.getEnd(), note.getImageUrl(), note.getCed());
    }

    private void requireKnown(final String faction) {
        if (!catalog.isKnownFaction(faction)) {
            log.info("Bulletin board not read: unknown faction. faction={}", faction);
            throw new UnknownFactionException(faction);
        }
    }
}
