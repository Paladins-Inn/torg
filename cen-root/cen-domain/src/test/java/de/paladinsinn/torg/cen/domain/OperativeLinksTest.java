/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The addresses that lead to the page of an operative (ADR-065). */
class OperativeLinksTest {
    private static final String ID = "0a1b2c3d-0001-4000-8000-0000000000e1";
    private static final SourceRef HERO = new SourceRef(SourceKind.OPERATIVE, UUID.fromString(ID));

    @ParameterizedTest
    @ValueSource(strings = {
        "https://dcis.example.org/operative/ID", "HTTP://DCIS.example.org:8443/dcis/OPERATIVE/ID/history?tab=1#top",
        "/operative/ID", "https://dcis.example.org/api/operative/ID", "https://dcis.example.org/%6Fperative/ID",
        "https://dcis.example.org/operative/0a1b2c3d%2D0001-4000-8000-0000000000e1",
        "https://dcis.example.org/operative/../operative/./ID", "https://dcis.example.org/a/%2e%2E/operative//ID",
        "https:\\\\dcis.example.org\\operative\\ID", "https://dcis.example.org/oper\nati\tve/ID\r",
        "/../operative/ID", "/%zz/../operative/ID", "/operative/a1b2c3d-1-4000-8000-e1", "/operative/%20ID"
    })
    void anAddressThatLeadsToAnOperativeIsFound(final String address) {
        assertThat(OperativeLinks.in(List.of(address.replace("ID", ID)))).containsExactly(HERO);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "", "/", "https://dcis.example.org/operative", "https://dcis.example.org/operative/new",
        "https://dcis.example.org/missions/ID", "https://dcis.example.org/missions/ID?from=/operative/ID",
        "https://dcis.example.org/missions/#/operative/ID", "https://dcis.example.org/operative/../ID",
        "https://dcis.example.org/%256Fperative/ID", "mailto:operative"
    })
    void everyOtherAddressIsNone(final String address) {
        assertThat(OperativeLinks.in(List.of(address.replace("ID", ID)))).isEmpty();
    }

    @Test
    void everyOperativeIsFoundOnceInTheOrderOfTheLinks() {
        String other = "0a1b2c3d-0001-4000-8000-0000000000e2";
        assertThat(OperativeLinks.in(List.of("/operative/" + other, "/operative/" + ID, "/operative/" + other)))
                .extracting(SourceRef::id).containsExactly(UUID.fromString(other), HERO.id());
    }
}
