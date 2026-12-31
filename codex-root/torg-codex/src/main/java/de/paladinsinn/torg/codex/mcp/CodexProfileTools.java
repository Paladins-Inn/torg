/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import de.paladinsinn.torg.codex.api.security.CodexMcpCallers;
import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.core.security.api.ProfileChangesDto;
import de.paladinsinn.torg.core.security.api.UserProfileApiMapper;
import de.paladinsinn.torg.core.security.api.UserProfileDetailDto;
import de.paladinsinn.torg.core.security.api.UserProfileHistoryPageDto;
import de.paladinsinn.torg.core.security.api.UserProfilePageDto;
import de.paladinsinn.torg.core.security.api.UserProfileWriteDto;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryChangeQuery;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The MCP tools of the user profiles of torg-security (ADR-064, ADR-070). They follow the profile REST API
 * {@code /api/admin/user-profile}: the use cases decide the access, and the tools add the rules of the admin pages
 * (the lean profile list and the publication grants of the chief editor, everything else of the admin). The
 * DriveThruRPG key of a profile, the API keys, the Discord link, and closing the own account have no tool (ADR-070).
 */
public class CodexProfileTools {
    /** The default size of a page, as in the profile REST API. */
    static final int DEFAULT_PAGE_SIZE = 20;
    /** The largest size of a page, as in the profile REST API. */
    static final int MAX_PAGE_SIZE = 100;
    private static final String ID = "The id of the user profile.";
    private static final String CONFIRM = "The id of the user profile again, to confirm the action.";

    private final UserProfileQuery query;
    private final UserProfileCommand command;
    private final AccountLifecycle lifecycle;
    private final ProfileHistoryChangeQuery changes;
    private final ProfileAccess access;
    private final SecurityCallerFactory callers;
    private final UserProfileApiMapper mapper;

    /**
     * @param query     the query of the profiles.
     * @param command   the changes of the profiles.
     * @param lifecycle the closing, restoring, and retention hold of the profiles.
     * @param changes   the changes of a history entry.
     * @param access    the access rules of the profiles.
     * @param callers   the callers of the use cases.
     * @param mapper    the mapper of the profile REST API.
     */
    @SuppressWarnings("java:S107") // the ports of the profile REST API
    public CodexProfileTools(final UserProfileQuery query, final UserProfileCommand command,
                             final AccountLifecycle lifecycle, final ProfileHistoryChangeQuery changes,
                             final ProfileAccess access, final SecurityCallerFactory callers,
                             final UserProfileApiMapper mapper) {
        this.query = query;
        this.command = command;
        this.lifecycle = lifecycle;
        this.changes = changes;
        this.access = access;
        this.callers = callers;
        this.mapper = mapper;
    }

    /**
     * @return the own user profile.
     */
    @McpTool(name = "profile_me", description = "Shows the own user profile.",
            annotations = @McpTool.McpAnnotations(title = "My profile", readOnlyHint = true, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(McpAudience.PROFILE)
    public UserProfileDetailDto profileMe() {
        SecurityCaller caller = caller();
        return detail(own(caller), caller);
    }

    /**
     * @param name                         the new name, or {@code null} to keep it.
     * @param publiclyVisible              whether the profile is public, or {@code null} to keep it.
     * @param timeZone                     the time zone, or {@code null} to keep it.
     * @param preferredNotificationChannel the channel, or {@code null} to keep it.
     * @return the changed profile.
     */
    @McpTool(name = "profile_update_own", description = "Changes the name, the visibility, the time zone, or the"
            + " preferred notification channel (discord, email, none) of the own user profile.",
            annotations = @McpTool.McpAnnotations(title = "Change my profile", readOnlyHint = false,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true)
    public UserProfileDetailDto profileUpdateOwn(
            @McpToolParam(description = "The new name.", required = false) final String name,
            @McpToolParam(description = "Whether the profile is public.", required = false)
            final Boolean publiclyVisible,
            @McpToolParam(description = "The time zone, for example Europe/Berlin.", required = false)
            final String timeZone,
            @McpToolParam(description = "The preferred notification channel: discord, email, or none.",
                    required = false) final String preferredNotificationChannel) {
        SecurityCaller caller = caller();
        UserProfile own = own(caller);
        UserProfileWriteDto body = new UserProfileWriteDto(Objects.requireNonNullElse(name, own.getName()),
                Objects.requireNonNullElse(publiclyVisible, own.isPubliclyVisible()), timeZone, null,
                preferredNotificationChannel);
        return detail(command.update(own.getId(), mapper.toChanges(body), caller), caller);
    }

    /**
     * @param id   the profile.
     * @param page the page, or {@code null}.
     * @param size the size of the page, or {@code null}.
     * @return the history entries that the caller may see.
     */
    @McpTool(name = "profile_history", description = "Lists the history of a user profile, as far as the caller may"
            + " see it.",
            annotations = @McpTool.McpAnnotations(title = "History of a profile", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(McpAudience.PROFILE)
    public UserProfileHistoryPageDto profileHistory(
            @McpToolParam(description = ID) final UUID id,
            @McpToolParam(description = "The page, from 0.", required = false) final Integer page,
            @McpToolParam(description = "The size of the page, at most 100.", required = false) final Integer size) {
        return mapper.toHistoryPage(query.history(id, page(page, size), caller()));
    }

    /**
     * @param id    the profile.
     * @param entry the history entry.
     * @return the changes of the entry.
     */
    @McpTool(name = "profile_history_changes", description = "Shows the changed fields of a history entry of a user"
            + " profile.",
            annotations = @McpTool.McpAnnotations(title = "Changes of a history entry", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(McpAudience.PROFILE)
    public ProfileChangesDto profileHistoryChanges(@McpToolParam(description = ID) final UUID id,
                                                   @McpToolParam(description = "The id of the entry.")
                                                   final UUID entry) {
        return mapper.toChanges(changes.changes(id, entry, caller()));
    }

    /**
     * @param text          the search text, or {@code null}.
     * @param role          the role, or {@code null}.
     * @param includeLocked whether locked profiles are listed.
     * @param includeClosed whether closed profiles are listed.
     * @param page          the page, or {@code null}.
     * @param size          the size of the page, or {@code null}.
     * @return the profiles; the chief editor sees the lean list.
     */
    @McpTool(name = "profile_list", description = "Lists the user profiles: the lean list for chief editors, the full"
            + " list for administrators.",
            annotations = @McpTool.McpAnnotations(title = "List the profiles", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.CHIEF_EDITOR_OR_ADMIN)
    @SuppressWarnings("java:S107") // the filter of GET /api/admin/user-profile
    public UserProfilePageDto profileList(
            @McpToolParam(description = "The search text.", required = false) final String text,
            @McpToolParam(description = "A role, for example chief-editor.", required = false) final String role,
            @McpToolParam(description = "Whether locked profiles are listed.", required = false)
            final Boolean includeLocked,
            @McpToolParam(description = "Whether closed profiles are listed.", required = false)
            final Boolean includeClosed,
            @McpToolParam(description = "The page, from 0.", required = false) final Integer page,
            @McpToolParam(description = "The size of the page, at most 100.", required = false) final Integer size) {
        SecurityCaller caller = caller();
        return mapper.toPage(query.list(new UserProfileFilter(role == null || role.isBlank() ? null : role, text,
                Boolean.TRUE.equals(includeLocked), Boolean.TRUE.equals(includeClosed),
                query.listChoice(Map.<String, String>of()::get, caller)), page(page, size), caller));
    }

    /**
     * @param id the profile.
     * @return the profile as far as the caller may see it.
     */
    @McpTool(name = "profile_get", description = "Shows a user profile as far as the caller may see it.",
            annotations = @McpTool.McpAnnotations(title = "Show a profile", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.CHIEF_EDITOR_OR_ADMIN)
    public UserProfileDetailDto profileGet(@McpToolParam(description = ID) final UUID id) {
        SecurityCaller caller = caller();
        return detail(query.get(id, caller), caller);
    }

    /**
     * @param id   the profile.
     * @param role the role.
     * @return the changed profile.
     */
    @McpTool(name = "profile_grant_role", description = "Grants a role: the chief editor grants editors/<codex-id>,"
            + " the administrator also admin and chief-editor. Keycloak changes first.",
            annotations = @McpTool.McpAnnotations(title = "Grant a role", readOnlyHint = false,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.CHIEF_EDITOR_OR_ADMIN, write = true)
    public UserProfileDetailDto profileGrantRole(
            @McpToolParam(description = ID) final UUID id,
            @McpToolParam(description = "The role: admin, chief-editor, or editors/<codex-id>.") final String role) {
        SecurityCaller caller = caller();
        return detail(command.grantRole(id, role, caller), caller);
    }

    /**
     * @param id      the profile.
     * @param role    the role.
     * @param confirm the id again.
     * @return the changed profile.
     */
    @McpTool(name = "profile_revoke_role", description = "Revokes a role; nobody revokes the own role admin. Repeat"
            + " the id of the profile in confirm.",
            annotations = @McpTool.McpAnnotations(title = "Revoke a role", readOnlyHint = false,
                    destructiveHint = true, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.CHIEF_EDITOR_OR_ADMIN, write = true,
            confirm = "id")
    public UserProfileDetailDto profileRevokeRole(
            @McpToolParam(description = ID) final UUID id,
            @McpToolParam(description = "The role: admin, chief-editor, or editors/<codex-id>.") final String role,
            @McpToolParam(description = CONFIRM) final String confirm) {
        SecurityCaller caller = caller();
        return detail(command.revokeRole(id, role, caller), caller);
    }

    /**
     * @param id the profile.
     * @return the profile with the roles of Keycloak.
     */
    @McpTool(name = "profile_reload_roles", description = "Reads the roles of a user profile again from Keycloak.",
            annotations = @McpTool.McpAnnotations(title = "Reload the roles", readOnlyHint = false,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.ADMIN, write = true)
    public UserProfileDetailDto profileReloadRoles(@McpToolParam(description = ID) final UUID id) {
        SecurityCaller caller = caller();
        return detail(command.reloadRoles(id, caller), caller);
    }

    /**
     * @param id      the profile.
     * @param confirm the id again.
     * @return the locked profile.
     */
    @McpTool(name = "profile_lock", description = "Locks a user profile; it keeps no access. Repeat the id in"
            + " confirm.",
            annotations = @McpTool.McpAnnotations(title = "Lock a profile", readOnlyHint = false,
                    destructiveHint = true, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.ADMIN, write = true, confirm = "id")
    public UserProfileDetailDto profileLock(@McpToolParam(description = ID) final UUID id,
                                            @McpToolParam(description = CONFIRM) final String confirm) {
        SecurityCaller caller = caller();
        return detail(command.lock(id, caller), caller);
    }

    /**
     * @param id the profile.
     * @return the unlocked profile.
     */
    @McpTool(name = "profile_unlock", description = "Unlocks a user profile.",
            annotations = @McpTool.McpAnnotations(title = "Unlock a profile", readOnlyHint = false,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.ADMIN, write = true)
    public UserProfileDetailDto profileUnlock(@McpToolParam(description = ID) final UUID id) {
        SecurityCaller caller = caller();
        return detail(command.unlock(id, caller), caller);
    }

    /**
     * @param id      the profile; never the own one.
     * @param confirm the id again.
     * @return the closed profile.
     */
    @McpTool(name = "profile_close", description = "Closes the user profile of another user; it is deleted after"
            + " three years unless a retention hold applies. The own profile cannot be closed here. Repeat the id in"
            + " confirm.",
            annotations = @McpTool.McpAnnotations(title = "Close a profile", readOnlyHint = false,
                    destructiveHint = true, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.ADMIN, write = true, confirm = "id")
    public UserProfileDetailDto profileClose(@McpToolParam(description = ID) final UUID id,
                                             @McpToolParam(description = CONFIRM) final String confirm) {
        SecurityCaller caller = caller();
        if (caller.owns(id)) {
            // Closing the own account has no MCP tool (ADR-070).
            throw McpToolException.denied();
        }
        return detail(lifecycle.close(id, caller), caller);
    }

    /**
     * @param id the profile.
     * @return the restored profile.
     */
    @McpTool(name = "profile_restore", description = "Restores a closed user profile.",
            annotations = @McpTool.McpAnnotations(title = "Restore a profile", readOnlyHint = false,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.ADMIN, write = true)
    public UserProfileDetailDto profileRestore(@McpToolParam(description = ID) final UUID id) {
        SecurityCaller caller = caller();
        return detail(command.restore(id, caller), caller);
    }

    /**
     * @param id   the profile.
     * @param hold whether the retention hold applies.
     * @return the changed profile.
     */
    @McpTool(name = "profile_retention_hold", description = "Sets or ends the retention hold of a user profile, which"
            + " stops its deletion.",
            annotations = @McpTool.McpAnnotations(title = "Retention hold", readOnlyHint = false,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.ADMIN, write = true)
    public UserProfileDetailDto profileRetentionHold(@McpToolParam(description = ID) final UUID id,
                                                     @McpToolParam(description = "Whether the hold applies.")
                                                     final boolean hold) {
        SecurityCaller caller = caller();
        return detail(lifecycle.setRetentionHold(id, hold, caller), caller);
    }

    private SecurityCaller caller() {
        return callers.from(SecurityContextHolder.getContext().getAuthentication());
    }

    private UserProfile own(final SecurityCaller caller) {
        return query.findOwn(caller).orElseThrow(() -> new ProfileNotFoundException(null));
    }

    private UserProfileDetailDto detail(final UserProfile profile, final SecurityCaller caller) {
        return mapper.toDetail(profile, access.manages(caller, profile), access.seesContactData(caller, profile),
                access.isAdmin(caller), true, query.visibleAttributes(profile, caller));
    }

    private static PageRequest page(final Integer page, final Integer size) {
        return new PageRequest(Objects.requireNonNullElse(page, 0),
                Math.min(Objects.requireNonNullElse(size, DEFAULT_PAGE_SIZE), MAX_PAGE_SIZE));
    }
}
