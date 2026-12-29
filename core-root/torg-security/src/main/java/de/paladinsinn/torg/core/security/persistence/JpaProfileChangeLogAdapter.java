/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.persistence.history.ChangeKind;
import de.paladinsinn.torg.core.persistence.history.ChangeLog;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges.Change;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeLogPort;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Reads the change log of the user profiles with {@link ChangeLog} of torg-persistence (ADR-066).
 */
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaProfileChangeLogAdapter implements ProfileChangeLogPort {
    private static final Class<?> PROFILE = TorgUserProfileEntity.class;

    @NonNull
    private final ChangeLog changeLog;

    @Override
    public Optional<RecordedChange> find(final UUID profile, final long revision) {
        return changeLog.find(PROFILE, profile, revision).map(change -> new RecordedChange(
                change.revision().kind() == ChangeKind.CREATED, change.previousKnown(),
                change.fields().stream().map(field -> new Change(field.field(), field.oldValue(), field.newValue()))
                        .toList()));
    }

    @Override
    public boolean wasPubliclyVisible(final UUID profile, final long revision) {
        return changeLog.findState(PROFILE, profile, revision)
                .map(state -> Boolean.TRUE.equals(state.get("publiclyVisible"))).orElse(false);
    }
}
