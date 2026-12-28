/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageChange;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.FactionImageField;
import de.paladinsinn.torg.dcis.web.model.FactionImagesFormView;
import de.paladinsinn.torg.dcis.web.model.FactionImagesView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The views of the faction images (ADR-042, ADR-043) and the reading of the image form: remove before upload before
 * import before keep; an unchanged source URL is no new import. All names and ids are synthetic.
 */
class FactionImageViewMapperTest {
    private static final UUID LOGO = UUID.fromString("00000000-0000-4000-8000-00000000e001");
    private static final UUID SYMBOL = UUID.fromString("00000000-0000-4000-8000-00000000e002");
    private static final String SOURCE = "https://images.example.org/symbol.png";

    private final MessageLocalizer t = TestLocalizer.create();
    private final HistoryQuery history = mock(HistoryQuery.class);
    private FactionImageViewMapper mapper;
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        when(history.defaultText(HistoryOwnerType.FACTION, HistoryAction.MODIFIED)).thenReturn("Modified faction");
        mapper = new FactionImageViewMapper(t, history, Optional.of(url -> new byte[0]));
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
        assertThat(view.canEdit()).isTrue();
        assertThat(view.editUrl()).isEqualTo("/ctx/factions/syn-faction/images");
        FactionImagesView anonymous = mapper.images(frame, faction(), OperativeCaller.anonymous());
        assertThat(anonymous.canEdit()).isFalse();
        // Only ORGA and ADMIN see where an imported image came from.
        assertThat(anonymous.images()).extracting(FactionImagesView.Shown::sourceUrl).containsOnlyNulls();
        assertThat(mapper.images(frame, faction(), new OperativeCaller("judge", Set.of("JUDGE"))).images())
                .extracting(FactionImagesView.Shown::sourceUrl).containsOnlyNulls();
    }

    @Test
    void theFormShowsTheStoredValuesAndOnlyPngForTheFavicon() {
        FactionImagesFormView view = mapper.form(frame, faction(), Map.of(), null, null, "SYN");

        assertThat(view.action()).isEqualTo("/ctx/factions/syn-faction/images");
        assertThat(view.cancelUrl()).isEqualTo("/ctx/factions/syn-faction");
        assertThat(view.historyEntry()).isEqualTo("Modified faction");
        assertThat(view.errors()).isEmpty();
        assertThat(view.fields()).extracting(FactionImageField::kind).containsExactly("logo", "favicon", "symbol");
        FactionImageField logo = view.fields().get(0);
        assertThat(logo.src()).isEqualTo("/ctx/images/" + LOGO);
        assertThat(logo.alt()).isEqualTo("SYN logo");
        assertThat(logo.url()).isNull();
        assertThat(logo.accept()).isEqualTo("image/png,image/jpeg,image/webp");
        FactionImageField favicon = view.fields().get(1);
        assertThat(favicon.src()).isNull();
        assertThat(favicon.accept()).isEqualTo("image/png");
        assertThat(view.fields().get(2).url()).isEqualTo(SOURCE);
    }

    @Test
    void aRejectedFormKeepsTheInputsAndShowsTheErrorsAtTheirImage() {
        Map<String, String> submitted = new HashMap<>();
        submitted.put("logoUrl", "http://intranet/logo.png");
        submitted.put("logoAlt", "SYN typed");
        InvalidFactionException invalid = InvalidFactionException.of(List.of(
                Violation.of("logo", Violation.IMAGE_IMPORT_FORBIDDEN, "http://intranet/logo.png"),
                Violation.of("faviconAlt", Violation.LENGTH, 0, 250)));

        FactionImagesFormView view = mapper.form(frame, faction(), submitted, "SYN entry", invalid, "SYN");

        assertThat(view.historyEntry()).isEqualTo("SYN entry");
        assertThat(view.errors()).hasSize(2);
        assertThat(view.fields().get(0).url()).isEqualTo("http://intranet/logo.png");
        assertThat(view.fields().get(0).alt()).isEqualTo("SYN typed");
        assertThat(view.fields().get(0).error()).contains("public server");
        assertThat(view.fields().get(1).altError()).isNotNull();
        assertThat(view.fields().get(2).error()).isNull();
    }

    @Test
    void theFormReadsOneChangePerImage() {
        Map<String, String> params = new HashMap<>();
        params.put("logoRemove", "true");
        params.put("faviconAlt", "SYN icon");
        params.put("symbolUrl", "https://images.example.org/new.png");
        params.put("symbolAlt", "SYN symbol");
        MultipartFile favicon = new MockMultipartFile("faviconFile", new byte[]{1, 2});

        assertThat(FactionImagePagesController.changes(faction(), params, null, favicon, null)).containsExactly(
                FactionImageChange.remove(FactionImageKind.LOGO),
                FactionImageChange.upload(FactionImageKind.FAVICON, new byte[]{1, 2}, "SYN icon"),
                FactionImageChange.importFrom(FactionImageKind.SYMBOL, "https://images.example.org/new.png",
                        "SYN symbol"));
    }

    @Test
    void anUnchangedSourceUrlOrAnEmptyFileKeepsTheImage() {
        Map<String, String> params = new HashMap<>();
        // The stored source has no query: the same URL with a token is no new import.
        params.put("symbolUrl", SOURCE + "?token=synthetic#part");
        params.put("logoUrl", " ");
        params.put("logoRemove", "false");

        assertThat(FactionImagePagesController.changes(faction(), params,
                new MockMultipartFile("logoFile", new byte[0]))).containsExactly(
                FactionImageChange.keep(FactionImageKind.LOGO, null),
                FactionImageChange.keep(FactionImageKind.FAVICON, null),
                FactionImageChange.keep(FactionImageKind.SYMBOL, null));
    }

    @Test
    void anUnreadableUploadIsAnInvalidImage() {
        MultipartFile broken = new MockMultipartFile("logoFile", new byte[]{1}) {
            @Override
            public byte[] getBytes() throws IOException {
                throw new IOException("synthetic");
            }

            @Override
            public InputStream getInputStream() throws IOException {
                throw new IOException("synthetic");
            }
        };

        assertThatThrownBy(() -> FactionImagePagesController.changes(faction(), Map.of(), broken))
                .isInstanceOfSatisfying(InvalidFactionException.class, e -> assertThat(e.violationCodes())
                        .containsExactly(Violation.of("logo", Violation.IMAGE_INVALID)));
    }
}
