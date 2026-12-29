/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.FactionImagesView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The view of the faction images (ADR-042, ADR-043). All names and ids are synthetic.
 */
class FactionImageViewMapperTest {
    private static final UUID LOGO = UUID.fromString("00000000-0000-4000-8000-00000000e001");
    private static final UUID SYMBOL = UUID.fromString("00000000-0000-4000-8000-00000000e002");
    private static final String SOURCE = "https://images.example.org/symbol.png";

    private final MessageLocalizer t = TestLocalizer.create();
    private FactionImageViewMapper mapper;
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        mapper = new FactionImageViewMapper(t);
        frame = new Frame(t, "/ctx", "syn-faction", new Brand("DCIS", null), List.of(), List.of(), true, true, "orga",
                null, "/ctx/factions", List.of());
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static Faction faction() {
        return Faction.builder().id(UUID.randomUUID()).slug("syn-faction").name("SYN")
                .logo(new FactionImage(LOGO, null, "SYN logo"))
                .symbol(new FactionImage(SYMBOL, SOURCE, null)).build();
    }

    @Test
    void theDetailPageShowsTheImagesWithTheirSourceAsText() {
        FactionImagesView view = mapper.images(frame, faction(), new OperativeCaller("orga", Set.of("ORGA")));

        assertThat(view.images()).containsExactly(
                new FactionImagesView.Shown("Logo", "/ctx/images/" + LOGO, "SYN logo", null, null),
                new FactionImagesView.Shown("Symbol image", "/ctx/images/" + SYMBOL, "", SOURCE,
                        frame.image("/images/" + SYMBOL)));
        FactionImagesView anonymous = mapper.images(frame, faction(), OperativeCaller.anonymous());
        // Only ORGA and ADMIN see where an imported image came from.
        assertThat(anonymous.images()).extracting(FactionImagesView.Shown::sourceUrl).containsOnlyNulls();
        assertThat(mapper.images(frame, faction(), new OperativeCaller("judge", Set.of("JUDGE"))).images())
                .extracting(FactionImagesView.Shown::sourceUrl).containsOnlyNulls();
    }
}
