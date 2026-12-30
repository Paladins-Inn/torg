/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The field {@code newsConsentDeclaration} of the operative events reaches the source copy (ADR-041, ADR-065); an
 * event without it, as the DCIS sent it before, has no declaration.
 */
class ConsentDeclarationMappingTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String ID = "00000000-0000-4000-8000-0000000000d1";

    @Test
    void theDeclarationOfTheEventReachesTheCopy() {
        OperativeUpdatedV1 event = JSON.readValue("{\"id\":\"" + ID + "\",\"version\":2,\"name\":\"SYN Operative\","
                + "\"faction\":\"delphi-council\",\"newsConsent\":true,\"newsConsentDeclaration\":\"2026-12-31\"}",
                OperativeUpdatedV1.class);

        var source = new DcisEventMapperImpl().toSource(event);

        assertThat(source.newsConsentDeclaration()).isEqualTo("2026-12-31");
        assertThat(source.coversAiProcessing()).isTrue();
        assertThat(source.ref().id()).isEqualTo(UUID.fromString(ID));
    }

    @Test
    void anEventWithoutTheFieldHasNoDeclaration() {
        OperativeUpdatedV1 event = JSON.readValue("{\"id\":\"" + ID + "\",\"version\":2,\"name\":\"SYN Operative\","
                + "\"newsConsent\":true}", OperativeUpdatedV1.class);

        var source = new DcisEventMapperImpl().toSource(event);

        assertThat(source.newsConsentDeclaration()).isNull();
        assertThat(source.coversAiProcessing()).isFalse();
        assertThat(source.name()).as("the naming stays allowed").isEqualTo("SYN Operative");
    }
}
