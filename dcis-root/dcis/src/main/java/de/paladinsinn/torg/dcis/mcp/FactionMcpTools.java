/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.dcis.api.dto.CosmDto;
import de.paladinsinn.torg.dcis.api.dto.FactionDetailDto;
import de.paladinsinn.torg.dcis.api.dto.FactionPageDto;
import de.paladinsinn.torg.dcis.api.dto.FactionSummaryDto;
import de.paladinsinn.torg.dcis.api.dto.FactionWriteDto;
import de.paladinsinn.torg.dcis.api.dto.FactionXpDto;
import de.paladinsinn.torg.dcis.api.dto.FactionXpWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.DecisionPointApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.FactionApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.FactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageChange;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.domain.model.FactionSlug;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * The MCP tools of the factions, their XP balances, and the cosms (ADR-043, ADR-062, ADR-070), like the REST API at
 * {@code /api/faction}: everyone reads, {@code ORGA} and {@code ADMIN} create, change, and delete factions.
 */
@Component
@RequiredArgsConstructor
public class FactionMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.factions.enabled}. */
    public static final String GROUP = "factions";
    private static final Pattern UUID_FORMAT = Pattern.compile(FactionSlug.UUID_PATTERN);

    private final FactionQuery query;
    private final FactionCommand command;
    private final FactionImageCommand images;
    private final FactionXpQuery xp;
    private final FactionXpCommand xpCommand;
    private final FactionApiMapper mapper;
    private final DecisionPointApiMapper xpMapper;
    private final DcisMcpSupport support;

    /**
     * @param page the zero-based page.
     * @param size the page size.
     * @return a page of factions with their XP balances.
     */
    @McpTool(name = "factions_list", description = "Lists the factions of the DCIS with their cosm and XP balance.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public FactionPageDto factionsList(
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        FactionPageDto found = mapper.toPage(query.list(DcisMcpSupport.page(page, size)), support.getLocalizer());
        Map<String, FactionXp> balances = xp.balances();
        return new FactionPageDto(found.content().stream()
                .map(summary -> new FactionSummaryDto(summary.slug(), summary.name(), summary.cosm(),
                        balance(balances, summary.slug()))).toList(),
                found.page(), found.size(), found.totalElements(), found.totalPages());
    }

    /**
     * @param faction the slug or the id of the faction.
     * @return the faction.
     */
    @McpTool(name = "faction_get", description = "Shows a faction with its images and XP balance.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public FactionDetailDto factionGet(
            @McpToolParam(description = "The slug or the id of the faction.") final String faction) {
        Faction found = (isId(faction) ? query.findById(UUID.fromString(faction)) : query.findBySlug(faction))
                .orElseThrow(() -> new FactionNotFoundException(faction));
        return withXp(mapper.toDetail(found, support.getLocalizer(), support.caller().isPrivileged()));
    }

    /**
     * @return the cosms known to the DCIS.
     */
    @McpTool(name = "cosms_list", description = "Lists the cosms known to the DCIS.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public List<CosmDto> cosmsList() {
        return support.getFactions().cosms().stream()
                .map(slug -> new CosmDto(slug, support.getFactions().cosmLabel(support.getLocalizer(), slug)))
                .toList();
    }

    /**
     * @param faction the slug of the faction.
     * @return the XP balance of the faction.
     */
    @McpTool(name = "faction_xp_get", description = "Shows the XP balance of a faction (ADR-062).",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public FactionXpDto factionXpGet(@McpToolParam(description = "The slug of the faction.") final String faction) {
        return xpMapper.toXp(xp.balance(faction));
    }

    /**
     * @param faction the fields of the new faction.
     * @return the created faction.
     */
    @McpTool(name = "faction_create", description = "Creates a faction. Needs the role orga or admin.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public FactionDetailDto factionCreate(
            @McpToolParam(description = "The fields of the new faction.") final FactionWriteDto faction) {
        Faction saved = command.create(mapper.toFaction(faction), faction.historyEntry(), support.caller());
        return withXp(mapper.toDetail(saved, support.getLocalizer()));
    }

    /**
     * @param faction the slug or the id of the faction.
     * @param changes the new name, description, and system name.
     * @return the changed faction.
     */
    @McpTool(name = "faction_update", description = "Changes the name, description, and system name of a faction.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public FactionDetailDto factionUpdate(
            @McpToolParam(description = "The slug or the id of the faction.") final String faction,
            @McpToolParam(description = "The new fields; slug and cosm stay unchanged.") final FactionWriteDto changes) {
        Faction saved = isId(faction)
                ? command.update(UUID.fromString(faction), changes.name(), changes.description(),
                        changes.systemName(), changes.historyEntry(), support.caller())
                : command.updateBySlug(faction, changes.name(), changes.description(), changes.systemName(),
                        changes.historyEntry(), support.caller());
        return withXp(mapper.toDetail(saved, support.getLocalizer()));
    }

    /**
     * @param faction the slug or the id of the faction.
     * @param confirm the slug or the id of the faction again.
     * @return the deleted faction.
     */
    @McpTool(name = "faction_delete", description = "Deletes a faction that nothing uses. Needs confirm with the "
            + "exact value of faction.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, confirm = "faction",
            group = GROUP)
    public String factionDelete(
            @McpToolParam(description = "The slug or the id of the faction.") final String faction,
            @McpToolParam(description = "The exact value of faction, to confirm the deletion.", required = false)
            final String confirm) {
        if (isId(faction)) {
            command.delete(UUID.fromString(faction), support.caller());
        } else {
            command.deleteBySlug(faction, support.caller());
        }
        return faction;
    }

    /**
     * @param faction   the slug of the faction.
     * @param changes   the new balance, the balance the caller saw, and the history entry.
     * @return the new XP balance.
     */
    @McpTool(name = "faction_xp_change", description = "Sets the XP balance of a faction (ADR-062).",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "JUDGE", "ADMIN"}, write = true, group = GROUP)
    public FactionXpDto factionXpChange(
            @McpToolParam(description = "The slug of the faction.") final String faction,
            @McpToolParam(description = "The new balance, the balance shown before, and the history entry.")
            final FactionXpWriteDto changes) {
        if (changes.balance() == null) {
            throw new InvalidDecisionPointException(List.of(Violation.of("balance", Violation.REQUIRED)));
        }
        return xpMapper.toXp(xpCommand.change(faction, changes.balance(), changes.expectedBalance(),
                changes.historyEntry(), support.caller()));
    }

    /**
     * @param faction      the slug of the faction.
     * @param kind         the image: logo, favicon, or symbol.
     * @param imageId      the id of an uploaded image; {@code null} for an import or for the alternative text only.
     * @param sourceUrl    the public https address of an image to import once; {@code null} for none.
     * @param alt          the alternative text.
     * @param historyEntry the text of the history entry.
     * @return the changed faction.
     */
    @McpTool(name = "faction_image_set", description = "Sets an image of a faction from an uploaded image or by a "
            + "one-time import from a public https address, or changes its alternative text.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = true))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP,
            openWorld = true)
    public FactionDetailDto factionImageSet(
            @McpToolParam(description = "The slug of the faction.") final String faction,
            @McpToolParam(description = "The image: logo, favicon, or symbol.") final String kind,
            @McpToolParam(description = "The id of an uploaded image.", required = false) final UUID imageId,
            @McpToolParam(description = "A public https address to import the image from.", required = false)
            final String sourceUrl,
            @McpToolParam(description = "The alternative text.", required = false) final String alt,
            @McpToolParam(description = "The text of the history entry.", required = false) final String historyEntry) {
        FactionImageKind image = kind(kind);
        FactionImageChange change;
        if (imageId != null && sourceUrl != null) {
            throw new IllegalArgumentException("Either imageId or sourceUrl, not both.");
        } else if (imageId != null) {
            change = FactionImageChange.attach(image, imageId, alt);
        } else if (sourceUrl != null) {
            change = FactionImageChange.importFrom(image, sourceUrl, alt);
        } else {
            change = FactionImageChange.keep(image, alt);
        }
        return mapper.toDetail(images.changeImagesBySlug(faction, List.of(change), historyEntry, support.caller()),
                support.getLocalizer(), true);
    }

    /**
     * @param faction      the slug of the faction.
     * @param kind         the image: logo, favicon, or symbol.
     * @param historyEntry the text of the history entry.
     * @return the changed faction.
     */
    @McpTool(name = "faction_image_remove", description = "Removes an image of a faction.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public FactionDetailDto factionImageRemove(
            @McpToolParam(description = "The slug of the faction.") final String faction,
            @McpToolParam(description = "The image: logo, favicon, or symbol.") final String kind,
            @McpToolParam(description = "The text of the history entry.", required = false) final String historyEntry) {
        return mapper.toDetail(images.changeImagesBySlug(faction, List.of(FactionImageChange.remove(kind(kind))),
                historyEntry, support.caller()), support.getLocalizer(), true);
    }

    private FactionDetailDto withXp(final FactionDetailDto detail) {
        return new FactionDetailDto(detail.id(), detail.slug(), detail.name(), detail.description(), detail.cosm(),
                detail.cosmId(), detail.systemName(), detail.created(), detail.modified(), detail.logo(),
                detail.favicon(), detail.symbol(), balance(xp.balances(), detail.slug()));
    }

    private static Integer balance(final Map<String, FactionXp> balances, final String slug) {
        FactionXp account = balances.get(slug);
        return account == null ? 0 : account.getBalance();
    }

    private static boolean isId(final String faction) {
        return faction != null && UUID_FORMAT.matcher(faction).matches();
    }

    private static FactionImageKind kind(final String kind) {
        return FactionImageKind.ofSlug(kind).orElseThrow(() -> new IllegalArgumentException("Unknown image: " + kind));
    }
}
