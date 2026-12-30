/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.cloud;

import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The event of an operative names the version of the declaration of its consent (ADR-041), so the receivers know what
 * the consent covers; without a consent, the field is {@code null}.
 */
class OperativeConsentDeclarationEventTest {
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 31, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final Clock CLOCK = Clock.fixed(NOW.toInstant(), ZoneOffset.UTC);
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-0000000000d1");
    private static final UUID OWNER = UUID.fromString("90000000-0000-4000-8000-0000000000d2");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void theEventCarriesTheVersionOfTheConfirmedDeclaration() {
        JsonNode granted = json(operative().grantNewsConsent("2026-12-31", CLOCK));
        JsonNode older = json(operative().grantNewsConsent("2026-12-29", CLOCK));

        assertThat(granted.get("newsConsent").asBoolean()).isTrue();
        assertThat(granted.get("newsConsentDeclaration").asString()).isEqualTo("2026-12-31");
        assertThat(older.get("newsConsentDeclaration").asString()).isEqualTo("2026-12-29");
    }

    @Test
    void withoutAConsentTheVersionIsNull() {
        JsonNode none = json(operative());
        JsonNode ended = json(operative().grantNewsConsent("2026-12-31", CLOCK).endNewsConsent(CLOCK));

        assertThat(none.get("newsConsent").asBoolean()).isFalse();
        assertThat(none.get("newsConsentDeclaration").isNull()).isTrue();
        assertThat(ended.get("newsConsentDeclaration").isNull()).isTrue();
    }

    private static JsonNode json(final Operative operative) {
        OperativeEvent event = new OperativeEvent(DcisChange.UPDATED, operative,
                EventHistory.of(OWNER, null));
        return JSON.readTree(JSON.writeValueAsString(DcisCloudEvents.of(event).orElseThrow()));
    }

    private static Operative operative() {
        return Operative.builder().id(ID).version(4).created(NOW).faction("syn-alpha").owner(OWNER)
                .name("Syn Consenting Operative").xp(10).build();
    }
}
