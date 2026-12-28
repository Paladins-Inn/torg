/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.FactionImageCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.FactionImageField;
import de.paladinsinn.torg.core.content.image.web.ImageFieldView;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The framing of the symbol image of a faction (ADR-042): stored for an upload and for the unchanged image, never for an
 * imported or a missing one. The logo and the favicon have no framing, because the pages show them whole.
 */
class FactionSymbolFramingTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-00000000f001");
    private static final UUID BEFORE = UUID.fromString("00000000-0000-4000-8000-00000000f002");
    private static final UUID AFTER = UUID.fromString("00000000-0000-4000-8000-00000000f003");
    private static final OperativeCaller ORGA = new OperativeCaller("syn-orga", Set.of("ORGA"));

    private final FactionQuery query = mock(FactionQuery.class);
    private final FactionImageCommand command = mock(FactionImageCommand.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final Authentication auth = mock(Authentication.class);
    private final ImageFields imageFields = mock(ImageFields.class);
    private final FactionImagePagesController controller = new FactionImagePagesController(query, command, callers,
            mock(FactionSelection.class), mock(DcisViewMapper.class), mock(FactionViewMapper.class),
            mock(FactionImageViewMapper.class), imageFields);

    @BeforeEach
    void signIn() {
        when(callers.from(auth)).thenReturn(ORGA);
    }

    private static Faction faction(final UUID symbol) {
        return Faction.builder().id(ID).slug("syn-faction").name("SYN").cosm("core-earth")
                .symbol(symbol == null ? null : new FactionImage(symbol, null, "SYN symbol")).build();
    }

    private void save(final UUID before, final UUID after, final MultipartFile file) {
        when(query.findById(ID)).thenReturn(Optional.of(faction(before)));
        when(command.changeImages(any(), any(), any(), any())).thenReturn(faction(after));
        controller.save(ID, Map.of(), null, null, file, auth, new MockHttpServletRequest(),
                new MockHttpServletResponse(), new ConcurrentModel());
    }

    @Test
    void anUploadAndTheUnchangedImageAreFramed() {
        save(null, AFTER, new MockMultipartFile("symbolFile", "a.png", "image/png", new byte[]{1}));
        verify(imageFields).frame("symbol", AFTER, true, ORGA);

        save(BEFORE, BEFORE, new MockMultipartFile("symbolFile", new byte[0]));
        verify(imageFields).frame("symbol", BEFORE, false, ORGA);
    }

    @Test
    void anImportedOrARemovedImageIsNotFramed() {
        save(BEFORE, AFTER, null);
        save(null, AFTER, null);
        save(BEFORE, null, null);

        verifyNoInteractions(imageFields);
    }

    @Test
    void onlyTheFieldOfTheSymbolImageOffersTheFraming() {
        ImageFieldView symbol = field("symbol");

        assertThat(symbol.framingName()).isEqualTo("symbolFraming");
        assertThat(symbol.aspectRatios()).containsExactly("16:9", "4:3", "1:1");
        assertThat(field("logo").hasFraming()).isFalse();
        assertThat(field("favicon").hasFraming()).isFalse();
    }

    private static ImageFieldView field(final String kind) {
        return ImageFieldViews.faction(TestLocalizer.create(), new FactionImageField(kind, "SYN", "SYN hint", null,
                null, null, "image/png", null, null), false);
    }
}
