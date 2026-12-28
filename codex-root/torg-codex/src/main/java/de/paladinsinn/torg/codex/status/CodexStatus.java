/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.status;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * The call of the footer of the Torg Codex to the configuration of the status page. The JTE templates have no access
 * to beans, so the footer calls this static method, which finds the bean of the current request.
 */
public final class CodexStatus {
    private CodexStatus() {
    }

    /**
     * @return the address of the status page; {@code null} if none is configured or there is no request, so the footer
     *         shows no link.
     */
    public static String url() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return null;
        }
        HttpServletRequest request = attributes.getRequest();
        var context = RequestContextUtils.findWebApplicationContext(request);
        var properties = context == null ? null : context.getBeanProvider(CodexStatusProperties.class).getIfAvailable();
        return properties == null ? null : properties.link();
    }
}
