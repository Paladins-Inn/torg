/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.api.security.CodexAdministration;
import de.paladinsinn.torg.codex.api.security.CodexSignIns;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.web.notification.CsrfViewModel;
import de.paladinsinn.torg.codex.web.notification.WebNotificationSupport;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * Builds the shared chrome of the admin pages: title, CSRF metadata, toast region, the user name of the signed-in
 * editor (ADR-064), never the identity provider's subject or issuer, and the sidebar navigation to every editable
 * category (ADR-029).
 */
@Component
@RequiredArgsConstructor
class EditorialChrome {
    private static final String SUFFIX = " · Torg Codex Administration";
    private static final String BASE = "/admin/catalog/";
    private final WebNotificationSupport notifications;

    /**
     * Chrome of a page outside any category.
     * @param title page title without the administration suffix
     * @param request current request
     * @return page chrome
     */
    EditorialViews.Chrome of(String title, HttpServletRequest request) {
        return of(title, null, request);
    }

    /**
     * Chrome of a page within a category, which the sidebar marks as current.
     * @param title page title without the administration suffix
     * @param area current category path segment, or {@code null} outside any category
     * @param request current request
     * @return page chrome
     */
    EditorialViews.Chrome of(String title, String area, HttpServletRequest request) {
        return new EditorialViews.Chrome(title + SUFFIX, CsrfViewModel.fromRequest(request),
                notifications.buildAdminToastRegion(request), editor(), areas(area));
    }

    /** Navigation to every editable category; card decks have no editor. */
    static List<EditorialViews.Option> areas(String current) {
        return Arrays.stream(CatalogArea.values()).filter(area -> area != CatalogArea.DECK)
                .map(area -> new EditorialViews.Option(BASE + area.slug(), area.displayName(),
                        area.slug().equals(current))).toList();
    }

    /** The name of the user profile of the OIDC sign-in (ADR-064), or {@code null} without one. */
    static String editor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return CodexSignIns.browserSso(authentication)
                ? CodexAdministration.profileName(CodexSignIns.userName(authentication)) : null;
    }
}
