/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The group settings of the single sign-on that the microservice chart sets ({@code kp.sso}, ADR-027, ADR-056): the
 * claim with the Keycloak groups and the parent group of the role groups. Other properties of {@code kp.sso} are
 * ignored here.
 */
@Getter
@Setter
@ConfigurationProperties(KpSsoProperties.PREFIX)
public class KpSsoProperties {
    /** The prefix of the properties. */
    public static final String PREFIX = "kp.sso";

    /** The claim with the full paths of the Keycloak groups. */
    private String groupsClaim = "groups";

    /** The parent group of the role groups, for example {@code torg-codex}; empty for top-level role groups. */
    private String roleGroupParent = "";
}
