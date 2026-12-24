/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.mapper;

import de.paladinsinn.torg.dcis.data.model.FactionImageColumns;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The images of a faction map to three groups of columns and back (ADR-042, ADR-043); no image means all columns
 * {@code NULL}. All ids are synthetic.
 */
class FactionEntityMapperImagesTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);
    private static final UUID IMAGE = UUID.fromString("00000000-0000-4000-8000-0000000001f1");

    private final FactionEntityMapper mapper = new FactionEntityMapperImpl();

    @Test
    void theImagesMapToTheirColumnsAndBack() {
        Faction faction = Faction.newFor("syn-map", "SYN Map", null, Faction.DEFAULT_COSM, Faction.DEFAULT_COSM_ID,
                        null, CLOCK)
                .withImage(FactionImageKind.LOGO, new FactionImage(IMAGE, "https://example.org/a.png", "SYN"), CLOCK)
                .withImage(FactionImageKind.SYMBOL, new FactionImage(IMAGE, null, null), CLOCK);

        var entity = mapper.toEntity(faction);
        assertThat(entity.getLogo().getImageId()).isEqualTo(IMAGE);
        assertThat(entity.getLogo().getSourceUrl()).isEqualTo("https://example.org/a.png");
        assertThat(entity.getFavicon()).isNull();

        Faction back = mapper.toDomain(entity);
        assertThat(back.getLogo()).isEqualTo(faction.getLogo());
        assertThat(back.getFavicon()).isNull();
        assertThat(back.getSymbol()).isEqualTo(new FactionImage(IMAGE, null, null));

        mapper.update(faction.withImage(FactionImageKind.LOGO, null, CLOCK), entity);
        assertThat(entity.getLogo()).isNull();
        assertThat(entity.getSymbol().getImageId()).isEqualTo(IMAGE);
    }

    @Test
    void columnsWithoutImageIdAreNoImage() {
        assertThat(mapper.toImage(null)).isNull();
        assertThat(mapper.toImage(new FactionImageColumns())).isNull();
        assertThat(mapper.toColumns(null)).isNull();
    }
}
