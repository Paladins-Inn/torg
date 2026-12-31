/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.security.AdminRole;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;

/**
 * What every MCP tool of Core Earth News needs (ADR-070): the callers of the use cases from the authentication that the
 * filter chain put into the security context of the request thread, the shown state of an article, and the paging. The
 * callers come from the factories of the pages ({@link EditorCallerFactory}, {@link SecurityCallerFactory},
 * {@link AdminRole}), so a tool decides nothing about a caller on its own.
 */
@Component
public class CenMcpSupport {
    /** The default page size of the lists. */
    public static final int DEFAULT_PAGE_SIZE = 20;
    /** The largest page the tools deliver. */
    public static final int MAX_PAGE_SIZE = 100;
    /** The violation of an unknown state of an article. */
    static final String STATE = "state";
    /** The violation of an unknown notice of an article. */
    static final String NOTICE = "notice";
    /** The violation of an unknown kind of DCIS object. */
    static final String KIND = "kind";

    private final EditorCallerFactory editors;
    private final SecurityCallerFactory securityCallers;
    private final UserProfileQuery profiles;

    /**
     * @param editors         the factory of the editors of the use cases.
     * @param securityCallers the factory of the callers of the profile use cases of torg-security.
     * @param profiles        the query of the user profiles, for the author of a system information.
     */
    public CenMcpSupport(final EditorCallerFactory editors, final SecurityCallerFactory securityCallers,
                         final UserProfileQuery profiles) {
        this.editors = editors;
        this.securityCallers = securityCallers;
        this.profiles = profiles;
    }

    /**
     * @return the authentication of the request; {@code null} without one.
     */
    public Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    /**
     * @return the editor of the use cases; without an editor role one who edits no faction.
     */
    public EditorCaller editor() {
        return editors.from(authentication());
    }

    /**
     * @return the caller of the profile use cases of torg-security.
     */
    public SecurityCaller securityCaller() {
        return securityCallers.from(authentication());
    }

    /**
     * @return the caller of the system information: the name of the user profile, else the user name of the login, as
     *         on the admin pages (ADR-059).
     */
    public SystemInformationCaller systemInformationCaller() {
        Authentication authentication = authentication();
        String name = profiles.findOwn(securityCaller()).map(UserProfile::getName)
                .filter(found -> !found.isBlank()).orElseGet(authentication::getName);
        return new SystemInformationCaller(name, AdminRole.isHeldBy(authentication));
    }

    /**
     * @param id the id of a user profile.
     * @throws McpToolException with {@code denied} if it is the profile of the caller: nobody closes the own account
     *                          through MCP (ADR-070).
     */
    public void refuseOwnProfile(final UUID id) {
        if (id != null && id.equals(securityCaller().profileId())) {
            throw McpToolException.denied();
        }
    }

    /**
     * @param state  the state of the article as the caller read it, for example {@code DRAFT}.
     * @param notice the notice of the article as the caller read it; empty for none.
     * @return the shown state that the commands of the editor compare with the stored article.
     * @throws McpToolException with {@code invalid} for an unknown state or notice.
     */
    public static SeenArticle seen(final String state, final String notice) {
        return new SeenArticle(constant(ArticleState.values(), state, STATE),
                text(notice) == null ? null : constant(SourceNotice.values(), notice, NOTICE));
    }

    /**
     * @param kind the kind of DCIS object: its area, for example {@code decision-point}, or its name.
     * @return the kind.
     * @throws McpToolException with {@code invalid} for an unknown kind.
     */
    public static SourceKind kind(final String kind) {
        String wanted = text(kind) == null ? "" : kind.strip();
        return Arrays.stream(SourceKind.values())
                .filter(value -> value.area().equals(wanted) || value.name().equalsIgnoreCase(wanted)).findFirst()
                .orElseThrow(() -> McpToolException.invalid(KIND));
    }

    /**
     * @param page the page, counted from 1; {@code null} for the first.
     * @return the page, at least 1.
     */
    public static int page(final Integer page) {
        return page == null ? 1 : Math.max(page, 1);
    }

    /**
     * @param size the page size; {@code null} for the default.
     * @return the page size between 1 and {@link #MAX_PAGE_SIZE}.
     */
    public static int size(final Integer size) {
        return Math.clamp(size == null ? DEFAULT_PAGE_SIZE : size, 1, MAX_PAGE_SIZE);
    }

    /**
     * @param text an optional text.
     * @return the text; {@code null} if missing or blank.
     */
    public static String text(final String text) {
        return text == null || text.isBlank() ? null : text;
    }

    /**
     * @param language an optional language tag.
     * @return the language tag in lower case; {@code en} if missing.
     */
    public static String language(final String language) {
        return text(language) == null ? "en" : language.strip().toLowerCase(Locale.ROOT);
    }

    private static <E extends Enum<E>> E constant(final E[] values, final String value, final String violation) {
        String wanted = value == null ? "" : value.strip();
        return Arrays.stream(values).filter(constant -> constant.name().equalsIgnoreCase(wanted)).findFirst()
                .orElseThrow(() -> McpToolException.invalid(violation));
    }
}
