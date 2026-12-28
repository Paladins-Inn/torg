/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.config;

import de.paladinsinn.torg.core.security.web.RoleScopeNames;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** The names of the factions in the roles of the user profiles (ADR-044, ADR-064). */
class CenProfileWebConfigurationTest {
    @Test
    void theRolesNameTheFactionsAndAFactionWithoutATextKeepsItsSlug() {
        StaticMessageSource messages = new StaticMessageSource();
        messages.addMessage("faction.syn-named", Locale.GERMAN, "Synthetische Fraktion");
        RoleScopeNames names = new CenProfileWebConfiguration().cenFactionNames(messages);

        assertThat(names.nameOf("editor", "syn-named", Locale.GERMAN)).contains("Synthetische Fraktion");
        assertThat(names.nameOf("editor", "syn-unnamed", Locale.GERMAN)).isEmpty();
        assertThat(names.nameOf("other", "syn-named", Locale.GERMAN)).isEmpty();
    }
}
