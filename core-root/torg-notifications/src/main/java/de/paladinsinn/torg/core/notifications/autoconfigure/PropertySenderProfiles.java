/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.autoconfigure;

import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import de.paladinsinn.torg.core.notifications.api.SenderProfiles;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** The sender profiles of {@code torg.notifications.tenants}, checked at startup. */
public class PropertySenderProfiles implements SenderProfiles {
    private final Map<String, SenderProfile> profiles = new LinkedHashMap<>();

    public PropertySenderProfiles(Map<String, TorgNotificationsProperties.Tenant> tenants) {
        tenants.forEach((tenant, value) -> profiles.put(tenant, new SenderProfile(tenant, value.getDisplayName(),
                value.getEmailAddress(), value.getReplyTo(), value.getAccentColour(), value.getFooter(),
                value.getGuildId(), value.getDiscordChannels(), value.getInviteRoleIds(), value.getInviteMaxAge())));
    }

    @Override
    public Optional<SenderProfile> find(String tenant) {
        return Optional.ofNullable(profiles.get(tenant));
    }
}
