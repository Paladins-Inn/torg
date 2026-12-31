/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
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
import de.paladinsinn.torg.dcis.mcp.dto.ProfileMcpWriteDto;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * The MCP tools of the shared user profiles of torg-security (ADR-056, ADR-064, ADR-070), like the REST API at
 * {@code /api/user-profile}: the use cases decide which profiles and fields a caller sees and who changes, locks,
 * closes, and restores a profile; the role policy decides who grants and revokes roles. MCP offers no tool for the API
 * keys, the Discord link, and closing the own account (ADR-070).
 */
@Component
@RequiredArgsConstructor
public class ProfileMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.profiles.enabled}. */
    public static final String GROUP = "profiles";

    private final UserProfileQuery query;
    private final UserProfileCommand command;
    private final AccountLifecycle lifecycle;
    private final ProfileHistoryChangeQuery changes;
    private final ProfileAccess access;
    private final UserProfileApiMapper mapper;
    private final DcisMcpSupport support;

    /**
     * @param text          text searched in the names.
     * @param role          a role.
     * @param includeLocked whether locked profiles are listed.
     * @param includeClosed whether closed profiles are listed.
     * @param page          the zero-based page.
     * @param size          the page size.
     * @return a page of the profiles that the caller may see.
     */
    @McpTool(name = "profiles_list", description = "Lists the user profiles that the caller may see.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    @SuppressWarnings("java:S107") // a list takes its filter parameters
    public UserProfilePageDto profilesList(
            @McpToolParam(description = "Text searched in the names.", required = false) final String text,
            @McpToolParam(description = "A role, for example commander.", required = false) final String role,
            @McpToolParam(description = "Whether locked profiles are listed.", required = false)
            final Boolean includeLocked,
            @McpToolParam(description = "Whether closed profiles are listed.", required = false)
            final Boolean includeClosed,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        SecurityCaller caller = reader();
        return mapper.toPage(query.list(new UserProfileFilter(DcisMcpSupport.text(role), text,
                DcisMcpSupport.flag(includeLocked), DcisMcpSupport.flag(includeClosed),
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
    @McpAccess(group = GROUP)
    public UserProfileDetailDto profileGet(@McpToolParam(description = "The id of the profile.") final UUID id) {
        SecurityCaller caller = reader();
        return detail(query.get(id, caller), caller);
    }

    /**
     * @param id      the id of the profile.
     * @param profile the new name, visibility, time zone, attributes, and notification channel.
     * @return the changed profile.
     */
    @McpTool(name = "profile_update", description = "Changes the name, visibility, time zone, attributes, and "
            + "notification channel of a user profile.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public UserProfileDetailDto profileUpdate(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The new fields.") final ProfileMcpWriteDto profile) {
        SecurityCaller caller = support.securityCaller();
        UserProfileWriteDto body = new UserProfileWriteDto(profile.name(), profile.publiclyVisible(),
                profile.timeZone(), profile.attributes(), profile.preferredNotificationChannel());
        return detail(command.update(id, mapper.toChanges(body), caller), caller);
    }

    /**
     * @param id   the id of the profile.
     * @param role the role, for example {@code commander} or {@code judge}.
     * @return the changed profile.
     */
    @McpTool(name = "profile_role_grant", description = "Grants a role to a user profile, as the role policy allows.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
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
    @McpTool(name = "profile_role_revoke", description = "Revokes a role of a user profile, as the role policy "
            + "allows. Needs confirm with the exact id of the profile.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, confirm = "id", group = GROUP)
    public UserProfileDetailDto profileRoleRevoke(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The role.") final String role,
            @McpToolParam(description = "The exact id of the profile, to confirm.", required = false)
            final String confirm) {
        SecurityCaller caller = support.securityCaller();
        return detail(command.revokeRole(id, role, caller), caller);
    }

    /**
     * @param id      the id of the own profile.
     * @param role    the role to give up, for example {@code judge} or {@code orga}.
     * @param confirm the id of the profile again.
     * @return the changed profile.
     */
    @McpTool(name = "profile_role_resign", description = "Gives up an own role that only its holder resigns. Needs "
            + "confirm with the exact id of the profile.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, confirm = "id", group = GROUP)
    public UserProfileDetailDto profileRoleResign(
            @McpToolParam(description = "The id of the own profile.") final UUID id,
            @McpToolParam(description = "The role.") final String role,
            @McpToolParam(description = "The exact id of the profile, to confirm.", required = false)
            final String confirm) {
        SecurityCaller caller = support.securityCaller();
        return detail(command.resignRole(id, role, caller), caller);
    }

    /**
     * @param id the id of the profile.
     * @return the profile with the roles of the identity provider.
     */
    @McpTool(name = "profile_roles_reload", description = "Reads the roles of a user profile again from the identity "
            + "provider.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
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
    @McpTool(name = "profile_lock", description = "Locks a user profile: it signs in no more and writes nothing. "
            + "Needs confirm with the exact id.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = "ADMIN", write = true, confirm = "id", group = GROUP)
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
    @McpAccess(value = McpAudience.PROFILE, roles = "ADMIN", write = true, group = GROUP)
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
    @McpAccess(value = McpAudience.PROFILE, roles = {"JUDGE", "ADMIN"}, write = true, confirm = "id", group = GROUP)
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
    @McpTool(name = "profile_restore", description = "Restores a closed user profile.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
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
    @McpAccess(value = McpAudience.PROFILE, roles = "ADMIN", write = true, group = GROUP)
    public UserProfileDetailDto profileRetentionHold(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "True to hold, false to release.") final boolean hold) {
        SecurityCaller caller = support.securityCaller();
        return detail(lifecycle.setRetentionHold(id, hold, caller), caller);
    }

    /**
     * @param id         the id of the profile.
     * @param visibility the visibility of the entries: public, private, or secret.
     * @param page       the zero-based page.
     * @param size       the page size.
     * @return the history entries that the caller may see.
     */
    @McpTool(name = "profile_history", description = "Lists the history entries of a user profile that the caller "
            + "may see.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public UserProfileHistoryPageDto profileHistory(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The visibility: public, private, or secret.", required = false)
            final String visibility,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        SecurityCaller caller = reader();
        PageRequest request = page(page, size);
        return mapper.toHistoryPage(visibility == null ? query.history(id, request, caller)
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
    @McpAccess(group = GROUP)
    public ProfileChangesDto profileHistoryChanges(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The id of the history entry.") final UUID entry) {
        return mapper.toChanges(changes.changes(id, entry, reader()));
    }

    /**
     * @param id         the id of the profile.
     * @param visibility the visibility of the entry: public, private, or secret.
     * @param data       the text of the entry.
     * @return the new entry.
     */
    @McpTool(name = "profile_history_add", description = "Adds a manual history entry to a user profile.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public UserProfileHistoryEntryDto profileHistoryAdd(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The visibility: public, private, or secret.", required = false)
            final String visibility,
            @McpToolParam(description = "The text of the entry.") final String data) {
        return mapper.toHistoryEntry(command.addHistoryEntry(id, visibility == null ? null : visibilityOf(visibility),
                data, support.securityCaller()));
    }

    private SecurityCaller reader() {
        SecurityCaller caller = support.securityCaller();
        if (caller.isAnonymous() && !access.publicProfiles()) {
            throw McpToolException.denied();
        }
        return caller;
    }

    private UserProfileDetailDto detail(final UserProfile profile, final SecurityCaller caller) {
        return mapper.toDetail(profile, access.manages(caller, profile), access.seesContactData(caller, profile),
                access.isAdmin(caller), false, query.visibleAttributes(profile, caller));
    }

    private static PageRequest page(final Integer page, final Integer size) {
        de.paladinsinn.torg.dcis.application.port.PageRequest request = DcisMcpSupport.page(page, size);
        return new PageRequest(request.page(), request.size());
    }

    private static HistoryVisibility visibilityOf(final String slug) {
        return HistoryVisibility.ofSlug(slug).orElseThrow(() -> new InvalidProfileException(List.of(Violation.of(
                "visibility", Violation.NOT_ALLOWED,
                Arrays.stream(HistoryVisibility.values()).map(HistoryVisibility::slug).toList()))));
    }
}
