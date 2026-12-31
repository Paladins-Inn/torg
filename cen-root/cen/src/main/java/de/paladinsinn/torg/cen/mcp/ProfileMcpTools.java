/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.mcp.dto.ProfileMcpWriteDto;
import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.core.security.api.ProfileChangesDto;
import de.paladinsinn.torg.core.security.api.UserProfileApiMapper;
import de.paladinsinn.torg.core.security.api.UserProfileDetailDto;
import de.paladinsinn.torg.core.security.api.UserProfileHistoryEntryDto;
import de.paladinsinn.torg.core.security.api.UserProfileHistoryPageDto;
import de.paladinsinn.torg.core.security.api.UserProfilePageDto;
import de.paladinsinn.torg.core.security.api.UserProfileWriteDto;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryChangeQuery;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;
import org.mapstruct.factory.Mappers;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The MCP tools of the user profiles of Core Earth News (ADR-064, ADR-065, ADR-070), like the shared profile pages: every
 * signed-in user reads and changes the own profile; an administrator lists all profiles, grants and revokes the roles of
 * the closed list, locks, closes, and restores the profiles of others, and sets the retention hold. Anonymous callers
 * reach no profile, because CEN shows no profile publicly. The use cases of torg-security decide every case; a profile
 * that the caller may not see answers {@code not_found}. Nobody closes the own account through MCP.
 */
@Component
public class ProfileMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.profiles.enabled}. */
    public static final String GROUP = "profiles";

    private final UserProfileQuery query;
    private final UserProfileCommand command;
    private final AccountLifecycle lifecycle;
    private final ProfileHistoryChangeQuery changes;
    private final ProfileAccess access;
    private final CenMcpSupport support;
    private final UserProfileApiMapper mapper;

    /**
     * @param query     the query of the profiles.
     * @param command   the commands of the profiles.
     * @param lifecycle the closing, restoring, and retention hold.
     * @param changes   the changed values of the history entries.
     * @param access    the access rules of the profiles.
     * @param support   the support of the tools.
     */
    // Explicit constructor: CEN has no REST API, so torg-security provides no bean of its mapper.
    @Autowired
    public ProfileMcpTools(final UserProfileQuery query, final UserProfileCommand command,
                           final AccountLifecycle lifecycle, final ProfileHistoryChangeQuery changes,
                           final ProfileAccess access, final CenMcpSupport support) {
        this(query, command, lifecycle, changes, access, Mappers.getMapper(UserProfileApiMapper.class), support);
    }

    /**
     * @param query     the query of the profiles.
     * @param command   the commands of the profiles.
     * @param lifecycle the closing, restoring, and retention hold.
     * @param changes   the changed values of the history entries.
     * @param access    the access rules of the profiles.
     * @param mapper    the mapper of the REST API of torg-security.
     * @param support   the support of the tools.
     */
    @SuppressWarnings("java:S107") // the ports, the access rules, the mapper, and the support of the tools
    ProfileMcpTools(final UserProfileQuery query, final UserProfileCommand command, final AccountLifecycle lifecycle,
                    final ProfileHistoryChangeQuery changes, final ProfileAccess access,
                    final UserProfileApiMapper mapper, final CenMcpSupport support) {
        this.query = query;
        this.command = command;
        this.lifecycle = lifecycle;
        this.changes = changes;
        this.access = access;
        this.mapper = mapper;
        this.support = support;
    }

    /**
     * @param text          text searched in the names.
     * @param role          a role.
     * @param includeLocked whether locked profiles are listed.
     * @param includeClosed whether closed profiles are listed.
     * @param page          the page, counted from 1.
     * @param size          the page size.
     * @return a page of the profiles.
     */
    @McpTool(name = "profiles_list", description = "Lists the user profiles of Core Earth News; administrators only.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, policies = CenMcpPolicy.ADMIN, group = GROUP)
    @SuppressWarnings("java:S107") // a list takes its filter parameters
    public UserProfilePageDto profilesList(
            @McpToolParam(description = "Text searched in the names, or the complete id.", required = false)
            final String text,
            @McpToolParam(description = "A role, for example editor or editor/delphi-council.", required = false)
            final String role,
            @McpToolParam(description = "Whether locked profiles are listed.", required = false)
            final Boolean includeLocked,
            @McpToolParam(description = "Whether closed profiles are listed.", required = false)
            final Boolean includeClosed,
            @McpToolParam(description = "The page, counted from 1.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        SecurityCaller caller = support.securityCaller();
        return mapper.toPage(query.list(new UserProfileFilter(CenMcpSupport.text(role), text,
                Boolean.TRUE.equals(includeLocked), Boolean.TRUE.equals(includeClosed),
                query.listChoice(parameter -> null, caller)), page(page, size), caller));
    }

    /**
     * @return the own user profile of the caller.
     */
    @McpTool(name = "profile_me", description = "Shows the own user profile of the caller.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public UserProfileDetailDto profileMe() {
        SecurityCaller caller = support.securityCaller();
        return detail(query.findOwn(caller).orElseThrow(() -> new ProfileNotFoundException(null)), caller);
    }

    /**
     * @param id the id of the profile.
     * @return the profile with the fields the caller may see.
     */
    @McpTool(name = "profile_get", description = "Shows a user profile with the fields the caller may see.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public UserProfileDetailDto profileGet(@McpToolParam(description = "The id of the profile.") final UUID id) {
        SecurityCaller caller = support.securityCaller();
        return detail(query.get(id, caller), caller);
    }

    /**
     * @param id      the id of the profile.
     * @param profile the new name and time zone.
     * @return the changed profile.
     */
    @McpTool(name = "profile_update", description = "Changes the name and the time zone of a user profile.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public UserProfileDetailDto profileUpdate(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The new name and time zone.") final ProfileMcpWriteDto profile) {
        SecurityCaller caller = support.securityCaller();
        // CEN shows no profile publicly, sends no notifications, and has no extension fields (ADR-065).
        UserProfileWriteDto body = new UserProfileWriteDto(profile.name(), false, profile.timeZone(), Map.of(), null);
        return detail(command.update(id, mapper.toChanges(body), caller), caller);
    }

    /**
     * @param id   the id of the profile.
     * @param role the role.
     * @return the changed profile.
     */
    @McpTool(name = "profile_role_grant", description = "Grants a role to a user profile: admin, editor, or "
            + "editor/<faction-slug>. The change goes to the single sign-on first.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.ADMIN, write = true, group = GROUP)
    public UserProfileDetailDto profileRoleGrant(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The role.") final String role) {
        SecurityCaller caller = support.securityCaller();
        return detail(command.grantRole(id, role, caller), caller);
    }

    /**
     * @param id      the id of the profile.
     * @param role    the role.
     * @param confirm the id of the profile again.
     * @return the changed profile.
     */
    @McpTool(name = "profile_role_revoke", description = "Revokes a role of a user profile; nobody revokes the own "
            + "role admin. Needs confirm with the exact id of the profile.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.ADMIN, write = true, confirm = "id",
            group = GROUP)
    public UserProfileDetailDto profileRoleRevoke(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The role.") final String role,
            @McpToolParam(description = "The exact id of the profile, to confirm.", required = false)
            final String confirm) {
        SecurityCaller caller = support.securityCaller();
        return detail(command.revokeRole(id, role, caller), caller);
    }

    /**
     * @param id the id of the profile.
     * @return the profile with the roles of the identity provider.
     */
    @McpTool(name = "profile_roles_reload", description = "Reads the roles of a user profile again from the single "
            + "sign-on.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.ADMIN, write = true, group = GROUP)
    public UserProfileDetailDto profileRolesReload(
            @McpToolParam(description = "The id of the profile.") final UUID id) {
        SecurityCaller caller = support.securityCaller();
        return detail(command.reloadRoles(id, caller), caller);
    }

    /**
     * @param id      the id of the profile.
     * @param confirm the id of the profile again.
     * @return the locked profile.
     */
    @McpTool(name = "profile_lock", description = "Locks a user profile: it signs in no more and changes nothing. "
            + "Needs confirm with the exact id.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.ADMIN, write = true, confirm = "id",
            group = GROUP)
    public UserProfileDetailDto profileLock(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The exact id of the profile, to confirm.", required = false)
            final String confirm) {
        SecurityCaller caller = support.securityCaller();
        return detail(command.lock(id, caller), caller);
    }

    /**
     * @param id the id of the profile.
     * @return the unlocked profile.
     */
    @McpTool(name = "profile_unlock", description = "Unlocks a locked user profile.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.ADMIN, write = true, group = GROUP)
    public UserProfileDetailDto profileUnlock(@McpToolParam(description = "The id of the profile.") final UUID id) {
        SecurityCaller caller = support.securityCaller();
        return detail(command.unlock(id, caller), caller);
    }

    /**
     * @param id      the id of the profile; never the own one.
     * @param confirm the id of the profile again.
     * @return the closed profile.
     */
    @McpTool(name = "profile_close", description = "Closes the user profile of another person; it is deleted after "
            + "its retention. The own profile is closed only in the web UI. Needs confirm with the exact id.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.ADMIN, write = true, confirm = "id",
            group = GROUP)
    public UserProfileDetailDto profileClose(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The exact id of the profile, to confirm.", required = false)
            final String confirm) {
        support.refuseOwnProfile(id);
        SecurityCaller caller = support.securityCaller();
        return detail(lifecycle.close(id, caller), caller);
    }

    /**
     * @param id the id of the profile.
     * @return the restored profile.
     */
    @McpTool(name = "profile_restore", description = "Restores a closed user profile before its deletion.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.ADMIN, write = true, group = GROUP)
    public UserProfileDetailDto profileRestore(@McpToolParam(description = "The id of the profile.") final UUID id) {
        SecurityCaller caller = support.securityCaller();
        return detail(command.restore(id, caller), caller);
    }

    /**
     * @param id   the id of the profile.
     * @param hold whether the profile is kept beyond its retention.
     * @return the changed profile.
     */
    @McpTool(name = "profile_retention_hold", description = "Keeps a closed user profile beyond its retention, or "
            + "releases the hold.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.ADMIN, write = true, group = GROUP)
    public UserProfileDetailDto profileRetentionHold(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "True to hold, false to release.") final boolean hold) {
        SecurityCaller caller = support.securityCaller();
        return detail(lifecycle.setRetentionHold(id, hold, caller), caller);
    }

    /**
     * @param id         the id of the profile.
     * @param visibility the visibility of the entries.
     * @param page       the page, counted from 1.
     * @param size       the page size.
     * @return the history entries that the caller may see.
     */
    @McpTool(name = "profile_history", description = "Lists the history entries of a user profile that the caller "
            + "may see.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public UserProfileHistoryPageDto profileHistory(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The visibility: public, private, or secret.", required = false)
            final String visibility,
            @McpToolParam(description = "The page, counted from 1.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        SecurityCaller caller = support.securityCaller();
        PageRequest request = page(page, size);
        return mapper.toHistoryPage(CenMcpSupport.text(visibility) == null ? query.history(id, request, caller)
                : query.history(id, visibilityOf(visibility), request, caller));
    }

    /**
     * @param id    the id of the profile.
     * @param entry the id of the history entry.
     * @return the changed values of the entry (ADR-066).
     */
    @McpTool(name = "profile_history_changes", description = "Shows the changed values of a history entry of a user "
            + "profile.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public ProfileChangesDto profileHistoryChanges(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The id of the history entry.") final UUID entry) {
        return mapper.toChanges(changes.changes(id, entry, support.securityCaller()));
    }

    /**
     * @param id         the id of the profile.
     * @param visibility the visibility of the entry.
     * @param data       the text of the entry.
     * @return the new entry.
     */
    @McpTool(name = "profile_history_add", description = "Adds a manual entry to the history of a user profile, as "
            + "the role policy allows.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public UserProfileHistoryEntryDto profileHistoryAdd(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The visibility: public, private, or secret.", required = false)
            final String visibility,
            @McpToolParam(description = "The text of the entry.") final String data) {
        return mapper.toHistoryEntry(command.addHistoryEntry(id, CenMcpSupport.text(visibility) == null ? null
                : visibilityOf(visibility), data, support.securityCaller()));
    }

    private UserProfileDetailDto detail(final UserProfile profile, final SecurityCaller caller) {
        return mapper.toDetail(profile, access.manages(caller, profile), access.seesContactData(caller, profile),
                access.isAdmin(caller), false, query.visibleAttributes(profile, caller));
    }

    private static PageRequest page(final Integer page, final Integer size) {
        return new PageRequest(CenMcpSupport.page(page) - 1, CenMcpSupport.size(size));
    }

    private static HistoryVisibility visibilityOf(final String slug) {
        return HistoryVisibility.ofSlug(slug.strip()).orElseThrow(() -> new InvalidProfileException(List.of(
                Violation.of("visibility", Violation.NOT_ALLOWED,
                        Arrays.stream(HistoryVisibility.values()).map(HistoryVisibility::slug).toList()))));
    }
}
