/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.support.Factions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The faction of the UI lives in the session and is checked against the known factions on every use (ADR-043).
 */
class FactionSelectionTest {
    private FactionSelection selection;

    @BeforeEach
    void setUp() {
        CatalogReferencePort catalog = new CatalogReferencePort() {
            @Override
            public List<String> factions() {
                return List.of("delphi-council", "other-faction");
            }

            @Override
            public List<String> cosms() {
                return List.of("core-earth");
            }
        };
        selection = new FactionSelection(new Factions(catalog, "delphi-council"));
    }

    @Test
    void withoutASessionTheDefaultFactionAppliesAndNoSessionIsCreated() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThat(selection.current(request)).isEqualTo("delphi-council");
        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void theSelectedFactionIsKeptInTheSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThat(selection.select(request, "other-faction")).isEqualTo("other-faction");

        MockHttpServletRequest next = new MockHttpServletRequest();
        next.setSession(request.getSession(false));
        assertThat(selection.current(next)).isEqualTo("other-faction");
    }

    @Test
    void anUnknownFactionIsNotStored() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThatThrownBy(() -> selection.select(request, "nobody")).isInstanceOf(UnknownFactionException.class);
        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void invalidValuesOfTheSessionFallBackToTheDefault() {
        for (Object stored : new Object[] {null, "dissolved-faction", 42}) {
            MockHttpSession session = new MockHttpSession();
            session.setAttribute(FactionSelection.ATTRIBUTE, stored);
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setSession(session);

            assertThat(selection.current(request)).as("stored %s", stored).isEqualTo("delphi-council");
        }
    }
}
