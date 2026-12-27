/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import java.util.Collection;
import java.util.Map;

/**
 * Gives closed lists of scopes of scoped role-group families to the role catalogue (ADR-064). An application defines a
 * bean of this type if the list lives in other configuration than {@code torg.security.roles.scopes}, for example Core
 * Earth News, whose family {@code editor} accepts only the factions of {@code cen.factions}. A family gets at most one
 * list: from the configuration or from one source.
 */
@FunctionalInterface
public interface RoleScopeSource {
    /**
     * @return the closed lists of scopes by family.
     */
    Map<String, ? extends Collection<String>> closedScopes();
}
