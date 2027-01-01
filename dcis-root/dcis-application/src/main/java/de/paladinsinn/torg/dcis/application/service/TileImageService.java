/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.NoteToOperativesPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ReportPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Report;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Reads the images of the tiles with one query per kind of object ({@link TileImageQuery}). */
@RequiredArgsConstructor
public class TileImageService implements TileImageQuery {
    @NonNull
    private final BriefingPersistencePort briefings;
    @NonNull
    private final ReportPersistencePort reports;
    @NonNull
    private final MissionPersistencePort missions;
    @NonNull
    private final NoteToOperativesPersistencePort notes;

    @Override
    public Map<UUID, String> briefingImages(final Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<Briefing> found = briefings.findByIds(Set.copyOf(ids));
        Map<UUID, String> images = missions
                .findByIds(found.stream().map(Briefing::getMission).collect(Collectors.toSet())).stream()
                .filter(mission -> present(mission.getImageUrl()))
                .collect(Collectors.toMap(Mission::getId, Mission::getImageUrl));
        Map<UUID, String> result = new HashMap<>();
        found.stream()
                .filter(briefing -> images.containsKey(briefing.getMission()))
                .forEach(briefing -> result.put(briefing.getId(), images.get(briefing.getMission())));
        return result;
    }

    @Override
    public Map<UUID, String> reportImages(final Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<Report> found = reports.findByIds(Set.copyOf(ids));
        Set<UUID> answered = found.stream()
                .filter(report -> !present(report.getImageUrl()))
                .map(Report::getNote)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, String> noteImages = answered.isEmpty() ? Map.of() : notes.findByIds(answered).stream()
                .filter(note -> present(note.getImageUrl()))
                .collect(Collectors.toMap(NoteToOperatives::getId, NoteToOperatives::getImageUrl));
        Map<UUID, String> result = new HashMap<>();
        for (Report report : found) {
            String image = present(report.getImageUrl()) ? report.getImageUrl()
                    : report.getNote() == null ? null : noteImages.get(report.getNote());
            if (image != null) {
                result.put(report.getId(), image);
            }
        }
        return result;
    }

    private static boolean present(final String url) {
        return url != null && !url.isBlank();
    }
}
