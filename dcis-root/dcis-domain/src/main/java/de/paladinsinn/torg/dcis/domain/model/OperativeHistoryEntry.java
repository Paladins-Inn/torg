/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import de.paladinsinn.torg.codex.domain.model.SuccessState;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A single entry of the operative's personnel file: the outcome of one mission.
 *
 * @author klenkes74
 * @since 1.0.0
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "missionUid")
@ToString(of = {"missionUid", "missionName", "missionDate", "xp", "payment", "success"})
public final class OperativeHistoryEntry {
    /** Default XP awarded per mission. */
    public static final long DEFAULT_XP = 5;
    /** Default payment per mission. */
    public static final long DEFAULT_PAYMENT = 200;

    private final OffsetDateTime created;
    private final OffsetDateTime modified;
    private final OffsetDateTime deleted;

    @Builder.Default
    private final UUID missionUid = UUID.randomUUID();
    private final String missionName;
    private final OffsetDateTime missionDate;

    @Builder.Default
    private final long xp = DEFAULT_XP;
    @Builder.Default
    private final long payment = DEFAULT_PAYMENT;

    @Builder.Default
    private final SuccessState success = SuccessState.NONE;
    private final String report;
}
