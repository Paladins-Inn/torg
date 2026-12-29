/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges.Change;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeExtension;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension.FragmentViewer;
import de.paladinsinn.torg.dcis.application.port.out.ChangeLogPort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.support.Factions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adds the blacklist and the commander factions to the changes of the history entries of a user profile (ADR-056, ADR-064,
 * ADR-066). The commander factions are public like the profile; the blacklist shows only to the viewers who manage the
 * profile, and a blocked user whom the viewer does not see stays without name.
 */
@Component
@RequiredArgsConstructor
public class DcisProfileChanges implements ProfileChangeExtension {
    private static final String BLACKLIST = "blacklist";
    private static final String COMMANDER_FACTIONS = "commanderFactions";

    private final ChangeLogPort changeLog;
    private final UserProfilePersistencePort profiles;
    private final Factions factions;
    private final MessageLocalizer t;

    @Override
    public List<Change> changes(final UUID profile, final long revision, final FragmentViewer viewer) {
        return changeLog.findProfileData(profile, revision).stream()
                .filter(change -> COMMANDER_FACTIONS.equals(change.field())
                        || BLACKLIST.equals(change.field()) && viewer.manages())
                .map(change -> new Change(change.field(), change.before(), change.after())).toList();
    }

    @Override
    public Optional<String> label(final String field) {
        return switch (field) {
            case BLACKLIST -> Optional.of(t.text("userProfiles.blacklist"));
            case COMMANDER_FACTIONS -> Optional.of(t.text("userProfiles.commanderFactions.tab"));
            default -> Optional.empty();
        };
    }

    @Override
    public Optional<String> text(final String field, final Object value, final FragmentViewer viewer) {
        return switch (field) {
            case BLACKLIST -> Optional.of(profiles.findAllById(List.of((UUID) value)).stream()
                    .filter(blocked -> sees(viewer, blocked)).map(UserProfile::getName).findFirst()
                    .orElseGet(() -> t.text("userProfiles.blacklist.hidden", value)));
            case COMMANDER_FACTIONS -> Optional.of(factions.labels(t).apply(value.toString()));
            default -> Optional.empty();
        };
    }

    private static boolean sees(final FragmentViewer viewer, final UserProfile profile) {
        return profile.getName() != null && (profile.isActive() && profile.isPubliclyVisible()
                || viewer.viewerHas(UserRole.ADMIN.getGroup()) || viewer.viewerHas(UserRole.JUDGE.getGroup()));
    }
}
