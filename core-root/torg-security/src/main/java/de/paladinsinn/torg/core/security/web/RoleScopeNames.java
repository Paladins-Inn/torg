/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import java.util.Locale;
import java.util.Optional;

/**
 * Names the scopes of scoped role-group families on the profile pages (ADR-064), for example the factions of Core Earth
 * News. An application defines at most one bean of this type; without it, or for a scope without a name, the pages show
 * the scope itself.
 */
@FunctionalInterface
public interface RoleScopeNames {
    /** Names no scope, so the pages show the scopes themselves. */
    RoleScopeNames NONE = (family, scope, locale) -> Optional.empty();

    /**
     * @param family the scoped role-group family, for example {@code editor}.
     * @param scope  the scope, for example the slug of a faction.
     * @param locale the language of the page.
     * @return the name of the scope as plain text; empty if it has none.
     */
    Optional<String> nameOf(String family, String scope, Locale locale);
}
