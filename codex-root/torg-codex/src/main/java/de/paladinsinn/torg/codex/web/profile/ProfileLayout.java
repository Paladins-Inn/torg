/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.profile;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import de.paladinsinn.torg.codex.web.codex.model.NavContextViewModel;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * The reader layout of the shared profile pages of torg-security (ADR-064): the layout view
 * {@code codex/layout/userProfile} ({@code torg.security.web.layout-view}) wraps every profile page in the reader layout
 * and needs its navigation. The JTE templates have no access to beans, so the template calls {@link #nav()}.
 */
public final class ProfileLayout {
    private ProfileLayout() {
    }

    /**
     * @return the navigation of the reader layout for the current request, without an active catalog area; the free-tier
     *         navigation outside a request.
     */
    public static NavContextViewModel nav() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            var context = RequestContextUtils.findWebApplicationContext(attributes.getRequest());
            CodexViewMapper mapper = context == null ? null : context.getBeanProvider(CodexViewMapper.class).getIfAvailable();
            if (mapper != null) {
                return mapper.toNavContext(null, SecurityContextHolder.getContext().getAuthentication());
            }
        }
        return NavContextViewModel.create((CatalogArea) null, false);
    }
}
