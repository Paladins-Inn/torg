/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.profiles;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.security.application.port.out.ProfileListKey;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileExtensionPersistencePort;
import de.paladinsinn.torg.dcis.data.model.UserProfileCommanderFaction;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.support.Factions;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.text.Collator;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * The profile list of torg-security filters and sorts the commanders by their factions (ADR-056, ADR-064). The commander factions
 * are as public as the profile. A withdrawn faction is offered only while a commander has it (ADR-043).
 */
@Component
@RequiredArgsConstructor
public class CommanderFactionListKey implements ProfileListKey {
    private final UserProfileExtensionPersistencePort extensions;
    private final Factions factions;
    /** Resolved with the request: the localizer needs the time zone of the profile, and so the use cases of the profiles. */
    private final ObjectProvider<MessageLocalizer> localizer;

    @Override
    public String parameter() {
        return "commanderFaction";
    }

    @Override
    public String labelKey() {
        return "userProfiles.commanderFactions.label";
    }

    @Override
    public String allKey() {
        return "userProfiles.commanderFactions.all";
    }

    @Override
    public String role() {
        return UserRole.COMMANDER.getGroup();
    }

    @Override
    public Class<?> entity() {
        return UserProfileCommanderFaction.class;
    }

    @Override
    public String profileField() {
        return "profile";
    }

    @Override
    public String valueField() {
        return "faction";
    }

    @Override
    public List<Choice> choices(final boolean everyProfile, final String selected) {
        MessageLocalizer t = localizer.getObject();
        Set<String> kept = new HashSet<>(extensions.usedCommanderFactions(everyProfile));
        kept.add(selected);
        UnaryOperator<String> label = factions.labels(t);
        return factions.choices(kept).stream().map(slug -> new Choice(slug, label.apply(slug)))
                .sorted(Comparator.comparing(Choice::label, Collator.getInstance(t.locale())).thenComparing(Choice::value))
                .toList();
    }

    @Override
    public Map<UUID, List<String>> labels(final Collection<UUID> profiles) {
        MessageLocalizer t = localizer.getObject();
        UnaryOperator<String> label = factions.labels(t);
        return extensions.commanderFactions(profiles).entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                entry -> entry.getValue().stream().map(label).sorted(Collator.getInstance(t.locale())).toList()));
    }
}
