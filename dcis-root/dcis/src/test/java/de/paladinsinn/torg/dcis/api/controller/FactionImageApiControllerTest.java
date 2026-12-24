/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.api.dto.FactionDetailDto;
import de.paladinsinn.torg.dcis.api.dto.FactionImageDto;
import de.paladinsinn.torg.dcis.api.dto.FactionImageWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.FactionApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageChange;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * The body of a faction image request (ADR-042): an uploaded image, an https URL, or only the alternative text, never
 * both; the representation names the image URL of the DCIS. All ids are synthetic.
 */
class FactionImageApiControllerTest {
    private static final UUID IMAGE = UUID.fromString("00000000-0000-4000-8000-00000000f001");

    @Test
    void theBodyChoosesTheChange() {
        assertThat(FactionImageApiController.change("logo", new FactionImageWriteDto(IMAGE, null, "a", null)))
                .isEqualTo(FactionImageChange.attach(FactionImageKind.LOGO, IMAGE, "a"));
        assertThat(FactionImageApiController.change("symbol",
                new FactionImageWriteDto(null, "https://example.org/a.png", null, null)))
                .isEqualTo(FactionImageChange.importFrom(FactionImageKind.SYMBOL, "https://example.org/a.png", null));
        assertThat(FactionImageApiController.change("favicon", new FactionImageWriteDto(null, null, "b", "c")))
                .isEqualTo(FactionImageChange.keep(FactionImageKind.FAVICON, "b"));
    }

    @Test
    void bothSourcesOrAnUnknownImageAreAMalformedRequest() {
        assertThatIllegalArgumentException().isThrownBy(() -> FactionImageApiController.change("logo",
                new FactionImageWriteDto(IMAGE, "https://example.org/a.png", null, null)));
        assertThatIllegalArgumentException().isThrownBy(() -> FactionImageApiController.change("banner",
                new FactionImageWriteDto(null, null, null, null)));
    }

    @Test
    void theRepresentationNamesTheImageUrlOfTheDcis() {
        FactionApiMapper mapper = new de.paladinsinn.torg.dcis.api.mapper.FactionApiMapperImpl();

        assertThat(mapper.toImage(new FactionImage(IMAGE, "https://example.org/a.png", "SYN")))
                .isEqualTo(new FactionImageDto("/images/" + IMAGE, IMAGE, null, "SYN"));
        assertThat(mapper.toImage(null)).isNull();
    }

    @Test
    void onlyPrivilegedCallersSeeTheSourceUrls() {
        FactionApiMapper mapper = new de.paladinsinn.torg.dcis.api.mapper.FactionApiMapperImpl();
        MessageLocalizer t = TestLocalizer.create();
        Faction faction = Faction.builder().id(IMAGE).slug("syn-faction").name("SYN").cosm("core-earth")
                .logo(new FactionImage(IMAGE, "https://example.org/a.png", null))
                .symbol(new FactionImage(IMAGE, null, "SYN")).build();

        FactionDetailDto privileged = mapper.toDetail(faction, t, true);
        FactionDetailDto reader = mapper.toDetail(faction, t, false);

        assertThat(privileged.logo().sourceUrl()).isEqualTo("https://example.org/a.png");
        assertThat(privileged.symbol().sourceUrl()).isNull();
        assertThat(privileged.favicon()).isNull();
        assertThat(privileged.slug()).isEqualTo("syn-faction");
        assertThat(reader.logo().sourceUrl()).isNull();
        assertThat(reader.logo().url()).isEqualTo("/images/" + IMAGE);
    }
}
