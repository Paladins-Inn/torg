/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.core.domain.rules.SuccessState;
import de.paladinsinn.torg.dcis.domain.model.OperativeHistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportEntry;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.UUID;

/**
 * One entry of the personnel file of an operative: a mission ({@link OperativeHistoryEntry}) or a report
 * ({@link OperativeReportEntry}), in one shape for the common list of both. The payment is never part of it: like the
 * money of the operative, it is never output.
 *
 * @param kind     whether the entry is a mission or a report.
 * @param uid      the mission or report uid.
 * @param name     the name of the mission or report.
 * @param date     the date of the mission or report.
 * @param xp       the XP awarded.
 * @param success  the success rating.
 * @param report   the text of the handler.
 * @param created  when the entry was created.
 * @param modified when the entry was last changed.
 * @param deleted  when the entry was deleted; {@code null} for entries that are not deleted.
 */
public record PersonnelFileEntry(
        Kind kind,
        UUID uid,
        String name,
        OffsetDateTime date,
        long xp,
        SuccessState success,
        String report,
        OffsetDateTime created,
        OffsetDateTime modified,
        OffsetDateTime deleted
) {
    /** Newest first by date (entries without date last), then by uid for a stable order. */
    public static final Comparator<PersonnelFileEntry> NEWEST_FIRST = Comparator
            .comparing(PersonnelFileEntry::date, Comparator.nullsLast(Comparator.<OffsetDateTime>reverseOrder()))
            .thenComparing(PersonnelFileEntry::uid);

    /** The kinds of personnel file entries. */
    public enum Kind {
        /** A mission, the link of {@link OperativeHistoryEntry}. */
        MISSION,
        /** A report, the link of {@link OperativeReportEntry}. */
        REPORT
    }

    /**
     * @param mission the mission link.
     * @return the mission as personnel file entry.
     */
    public static PersonnelFileEntry of(final OperativeHistoryEntry mission) {
        return new PersonnelFileEntry(Kind.MISSION, mission.getMissionUid(), mission.getMissionName(),
                mission.getMissionDate(), mission.getXp(), mission.getSuccess(),
                mission.getReport(), mission.getCreated(), mission.getModified(), mission.getDeleted());
    }

    /**
     * @param report the report link.
     * @return the report as personnel file entry.
     */
    public static PersonnelFileEntry of(final OperativeReportEntry report) {
        return new PersonnelFileEntry(Kind.REPORT, report.getReportUid(), report.getReportName(),
                report.getReportDate(), report.getXp(), report.getSuccess(), report.getReport(),
                report.getCreated(), report.getModified(), report.getDeleted());
    }
}
