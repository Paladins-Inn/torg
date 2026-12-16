/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialDisplayNames;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.web.notification.ToastRegionViewModel;
import de.paladinsinn.torg.codex.web.notification.WebNotificationSupport;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The admin chrome carries the sidebar navigation to every editable category (ADR-029). */
class EditorialChromeTest {
    private final WebNotificationSupport notifications = mock(WebNotificationSupport.class);
    private final EditorialDisplayNames names = mock(EditorialDisplayNames.class);
    private final EditorialChrome chrome = new EditorialChrome(notifications, names);
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @Test
    void aCategoryPageMarksItsCategoryAsCurrentInTheSidebar() {
        when(notifications.buildAdminToastRegion(request)).thenReturn(ToastRegionViewModel.empty());
        when(names.current()).thenReturn(new EditorialDisplayNames.Editor(UUID.randomUUID(), "Quinn", true));

        var result = chrome.of("Spells", "spells", request);

        assertThat(result.title()).isEqualTo("Spells · Torg Codex Administration");
        assertThat(result.editor()).isEqualTo("Quinn");
        assertThat(result.areas()).filteredOn(EditorialViews.Option::checked)
                .containsExactly(new EditorialViews.Option("/admin/catalog/spells", "Spells", true));
    }

    @Test
    void aPageOutsideAnyCategoryOffersEveryCategoryWithoutMarkingOne() {
        when(names.current()).thenThrow(EditorialCatalogException.denied("No editor."));

        var result = chrome.of("Display names", request);

        assertThat(result.editor()).isNull();
        assertThat(result.areas()).isNotEmpty().noneMatch(EditorialViews.Option::checked);
    }

    @Test
    void cardDecksAreNotOfferedBecauseTheyHaveNoEditor() {
        var areas = EditorialChrome.areas(null);

        assertThat(areas).hasSize(CatalogArea.values().length - 1)
                .extracting(EditorialViews.Option::value)
                .doesNotContain("/admin/catalog/" + CatalogArea.DECK.slug())
                .containsAll(Arrays.stream(CatalogArea.values()).filter(area -> area != CatalogArea.DECK)
                        .map(area -> "/admin/catalog/" + area.slug()).toList());
    }

    @Test
    void chromeWithoutNavigationHasNoCategoriesAndCopiesTheGivenOnes() {
        var plain = new EditorialViews.Chrome("t", null, null, null);
        var nullAreas = new EditorialViews.Chrome("t", null, null, null, null);

        assertThat(plain.areas()).isEmpty();
        assertThat(nullAreas.areas()).isEmpty();
    }
}
