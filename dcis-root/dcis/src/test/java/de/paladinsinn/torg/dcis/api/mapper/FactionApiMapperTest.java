/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.api.dto.FactionDetailDto;
import de.paladinsinn.torg.dcis.api.dto.FactionPageDto;
import de.paladinsinn.torg.dcis.api.dto.FactionSummaryDto;
import de.paladinsinn.torg.dcis.api.dto.FactionWriteDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FactionApiMapperTest {
    private final FactionApiMapper mapper = new FactionApiMapperImpl();
    private final MessageLocalizer t = TestLocalizer.create();
    private final OffsetDateTime created = OffsetDateTime.parse("2026-12-21T10:00:00Z");
    private final OffsetDateTime modified = OffsetDateTime.parse("2026-12-21T11:00:00Z");

    private Faction seed;
    private Faction invented;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.GERMAN);
        seed = Faction.builder().id(UUID.randomUUID()).slug("delphi-council").name("Stored Name")
                .description("Synthetic description").cosm("core-earth").cosmId(Faction.DEFAULT_COSM_ID).systemName("Own System")
                .created(created).modified(modified).build();
        invented = Faction.builder().id(UUID.randomUUID()).slug("invented-faction").name("Invented Faction")
                .cosm("tharkold").created(created).modified(created).build();
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void theCatalogTranslatesKnownFactionsAndTheTableNameIsTheFallback() {
        FactionSummaryDto translated = mapper.toSummary(seed, t);
        FactionSummaryDto fallback = mapper.toSummary(invented, t);

        assertThat(translated.slug()).isEqualTo("delphi-council");
        assertThat(translated.cosm()).isEqualTo("core-earth");
        assertThat(fallback.cosm()).isEqualTo("tharkold");
        assertThat(translated.name()).isEqualTo("Delphi-Rat");
        assertThat(fallback.name()).isEqualTo("Invented Faction");
        assertThat(mapper.toSummary(null, t)).isNull();
    }

    @Test
    void theDetailCarriesIdSlugDescriptionAndTimes() {
        FactionDetailDto dto = mapper.toDetail(seed, t);

        assertThat(dto.id()).isEqualTo(seed.getId());
        assertThat(dto.slug()).isEqualTo("delphi-council");
        assertThat(dto.name()).isEqualTo("Delphi-Rat");
        assertThat(dto.description()).isEqualTo("Synthetic description");
        assertThat(dto.cosm()).isEqualTo("core-earth");
        assertThat(dto.cosmId()).isEqualTo(Faction.DEFAULT_COSM_ID);
        assertThat(dto.systemName()).isEqualTo("Own System");
        assertThat(dto.created()).isEqualTo(created);
        assertThat(dto.modified()).isEqualTo(modified);
        assertThat(mapper.toDetail(invented, t).name()).isEqualTo("Invented Faction");
        assertThat(mapper.toDetail(null, t)).isNull();
    }

    @Test
    void thePageKeepsOrderAndCounts() {
        FactionPageDto page = mapper.toPage(new Page<>(List.of(seed, invented), 1, 2, 5), t);

        assertThat(page.content()).extracting(FactionSummaryDto::slug)
                .containsExactly("delphi-council", "invented-faction");
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(5);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(mapper.toPage(null, t)).isNull();
    }

    @Test
    void theWrittenFieldsBecomeANewFactionWithoutIdOrTimes() {
        Faction faction = mapper.toFaction(new FactionWriteDto("new-faction", "New Faction", "Synthetic", "aysle",
                "Own System", "Entry"));

        assertThat(faction.getSlug()).isEqualTo("new-faction");
        assertThat(faction.getName()).isEqualTo("New Faction");
        assertThat(faction.getDescription()).isEqualTo("Synthetic");
        assertThat(faction.getCosm()).isEqualTo("aysle");
        assertThat(faction.getSystemName()).isEqualTo("Own System");
        assertThat(faction.getId()).isNull();
        assertThat(faction.getCreated()).isNull();
        assertThat(faction.isDeleted()).isFalse();
    }
}
