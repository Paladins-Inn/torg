/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.dcis.api.mapper.ApiContext;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.Factions;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.UUID;

/**
 * What every MCP tool of the DCIS needs (ADR-070): the callers of the use cases from the authentication that the filter
 * chain put into the security context of the request thread, the context of the mappers of the REST API, the factions,
 * and the paging. The callers come from the factories of the REST API ({@link OperativeCallerFactory},
 * {@link SecurityCallerFactory}), so a tool decides nothing about a caller on its own.
 */
@Component
public class DcisMcpSupport {
    /** The default page size of the lists. */
    public static final int DEFAULT_PAGE_SIZE = 20;
    /** The largest page the tools deliver, like the REST API. */
    public static final int MAX_PAGE_SIZE = 100;

    private final OperativeCallerFactory callers;
    private final SecurityCallerFactory securityCallers;
    /** The texts of the mappers; the MCP server answers in English. */
    @Getter
    private final MessageLocalizer localizer;
    /** The factions (tenants) of the DCIS. */
    @Getter
    private final Factions factions;
    /** The context path of the application for the image URLs: empty at the root. */
    @Getter
    private final String contextPath;

    /**
     * @param callers         the factory of the callers of the DCIS use cases.
     * @param securityCallers the factory of the callers of the profile use cases of torg-security.
     * @param localizer       the texts.
     * @param factions        the factions.
     * @param contextPath     the context path of the servlet container.
     */
    public DcisMcpSupport(final OperativeCallerFactory callers, final SecurityCallerFactory securityCallers,
                          final MessageLocalizer localizer, final Factions factions,
                          @Value("${server.servlet.context-path:}") final String contextPath) {
        this.callers = callers;
        this.securityCallers = securityCallers;
        this.localizer = localizer;
        this.factions = factions;
        this.contextPath = "/".equals(contextPath) ? "" : Objects.requireNonNullElse(contextPath, "");
    }

    /**
     * @return the caller of the DCIS use cases; anonymous without a credential.
     */
    public OperativeCaller caller() {
        return callers.from(authentication());
    }

    /**
     * @return the caller of the profile use cases of torg-security.
     */
    public SecurityCaller securityCaller() {
        return securityCallers.from(authentication());
    }

    /**
     * @param caller the caller.
     * @return the context of the mappers of the REST API.
     */
    public ApiContext api(final OperativeCaller caller) {
        return new ApiContext(localizer, caller, contextPath, factions.cosmLabels(localizer));
    }

    /**
     * @param page the zero-based page; {@code null} for the first.
     * @param size the page size; {@code null} for the default, at most {@link #MAX_PAGE_SIZE}.
     * @return the page request.
     */
    public static PageRequest page(final Integer page, final Integer size) {
        return new PageRequest(page == null ? 0 : page,
                Math.min(size == null ? DEFAULT_PAGE_SIZE : size, MAX_PAGE_SIZE));
    }

    /**
     * @param value an optional switch.
     * @return the switch; {@code false} if missing.
     */
    public static boolean flag(final Boolean value) {
        return Boolean.TRUE.equals(value);
    }

    /**
     * @param text an optional text.
     * @return the text; {@code null} if missing or blank.
     */
    public static String text(final String text) {
        return text == null || text.isBlank() ? null : text;
    }

    /**
     * @param id the id of a user profile.
     * @throws McpToolException with {@code denied} if it is the profile of the caller:
     *         nobody closes the own account through MCP (ADR-070).
     */
    public void refuseOwnProfile(final UUID id) {
        if (id != null && id.equals(caller().profileId())) {
            throw McpToolException.denied();
        }
    }

    /**
     * @return the authentication of the request; {@code null} without one.
     */
    public Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }
}
