/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.systeminformation;

import de.paladinsinn.torg.core.content.systeminformation.SystemInformationBar;
import de.paladinsinn.torg.core.content.systeminformation.SystemInformationBarView;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * The calls of the layouts of the Torg Codex to the system information (ADR-059). The JTE templates have no access to
 * beans, so they call these static methods; the methods find the beans of the current request. Without a request, or
 * with the function switched off ({@code torg.system-information.enabled=false}), the bar is empty and the menu entry
 * is hidden.
 */
public final class CodexSystemInformation {
    private CodexSystemInformation() {
    }

    /**
     * @return the bar for the language of the current request; {@code null} if there is no message, its time window
     *         does not contain the present, or the function is off. Visitors without a login see it too.
     */
    public static SystemInformationBarView bar() {
        var bar = bean(SystemInformationBar.class);
        return bar == null ? null : bar.forLocale(LocaleContextHolder.getLocale()).orElse(null);
    }

    /** @return whether the current user is an admin of the system information and sees the admin menu entry. */
    public static boolean menuVisible() {
        var callers = bean(CodexSystemInformationCallers.class);
        return callers != null && callers.current().admin();
    }

    private static <T> T bean(final Class<T> type) {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return null;
        }
        HttpServletRequest request = attributes.getRequest();
        var context = RequestContextUtils.findWebApplicationContext(request);
        return context == null ? null : context.getBeanProvider(type).getIfAvailable();
    }
}
