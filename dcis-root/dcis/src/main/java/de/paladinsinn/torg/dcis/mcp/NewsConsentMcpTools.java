/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.dcis.api.dto.NewsConsentDeclarationDto;
import de.paladinsinn.torg.dcis.api.dto.NewsConsentDto;
import de.paladinsinn.torg.dcis.api.dto.NewsConsentEvidencePageDto;
import de.paladinsinn.torg.dcis.api.dto.NewsConsentRepetitionDto;
import de.paladinsinn.torg.dcis.api.mapper.NewsConsentApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentCommand;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceCommand;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceFilter;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceQuery;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentGrant;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentQuery;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentRepeatCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.UUID;

/**
 * The MCP tools of the consent to the naming of operatives in Core Earth News (ADR-041, ADR-070), like the REST API at
 * {@code /api/operative/{id}/news-consent}: the handler of an operative reads, grants, and withdraws the consent; only
 * {@code ADMIN} reads the evidences, holds them, and sends the consents again.
 */
@Component
@RequiredArgsConstructor
public class NewsConsentMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.news-consent.enabled}. */
    public static final String GROUP = "news-consent";
    private static final String ENGLISH = "en";

    private final OperativeQuery operatives;
    private final NewsConsentQuery query;
    private final NewsConsentCommand command;
    private final NewsConsentEvidenceQuery evidences;
    private final NewsConsentEvidenceCommand evidenceCommand;
    private final NewsConsentRepeatCommand repeats;
    private final NewsConsentApiMapper mapper;
    private final DcisMcpSupport support;

    /**
     * @param language the language of the declaration; English if empty.
     * @return the present consent declaration, which a grant must name.
     */
    @McpTool(name = "news_consent_declaration", description = "Shows the present consent declaration for the naming "
            + "of operatives in Core Earth News; a grant names its version and language.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public NewsConsentDeclarationDto newsConsentDeclaration(
            @McpToolParam(description = "The language: en, de, fr, or es.", required = false) final String language) {
        return mapper.toDeclaration(query.presentDeclaration(
                Objects.requireNonNullElse(DcisMcpSupport.text(language), ENGLISH)));
    }

    /**
     * @param operative the id of the operative.
     * @param faction   the faction named by the caller.
     * @return the consent of the operative.
     */
    @McpTool(name = "news_consent_get", description = "Shows the consent of an operative to its naming in Core Earth "
            + "News.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public NewsConsentDto newsConsentGet(
            @McpToolParam(description = "The id of the operative.") final UUID operative,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction) {
        Operative found = require(operative, faction);
        OperativeCaller caller = support.caller();
        if (!OperativeVisibility.canSeeNewsConsent(found, caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), operative);
        }
        return mapper.toConsent(found, query.presentDeclaration(support.getLocalizer().locale().getLanguage()));
    }

    /**
     * @param operative   the id of the operative.
     * @param faction     the faction named by the caller.
     * @param declaration the version of the declaration that the handler read.
     * @param language    the language of the declaration that the handler read.
     * @param confirmed   whether the handler confirms the declaration.
     * @return the id of the operative.
     */
    @McpTool(name = "news_consent_grant", description = "Grants the consent of the handler to the naming of an "
            + "operative in Core Earth News, with the version and language of the declaration the handler read.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public String newsConsentGrant(
            @McpToolParam(description = "The id of the operative.") final UUID operative,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The version of the declaration.") final String declaration,
            @McpToolParam(description = "The language of the declaration.") final String language,
            @McpToolParam(description = "True if the handler confirms the declaration.") final boolean confirmed) {
        command.grant(require(operative, faction).getFaction(), operative,
                new NewsConsentGrant(declaration, language, confirmed), support.caller());
        return operative.toString();
    }

    /**
     * @param operative          the id of the operative.
     * @param faction            the faction named by the caller.
     * @param requestedByHandler whether the handler asked for the withdrawal (a manager acting for the handler).
     * @return the id of the operative.
     */
    @McpTool(name = "news_consent_withdraw", description = "Withdraws the consent to the naming of an operative in "
            + "Core Earth News.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public String newsConsentWithdraw(
            @McpToolParam(description = "The id of the operative.") final UUID operative,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "True if the handler asked a manager for the withdrawal.", required = false)
            final Boolean requestedByHandler) {
        command.withdraw(require(operative, faction).getFaction(), operative,
                DcisMcpSupport.flag(requestedByHandler), support.caller());
        return operative.toString();
    }

    /**
     * @param operative the id of an operative.
     * @param profile   the id of a user profile.
     * @param page      the zero-based page.
     * @param size      the page size.
     * @return a page of evidences.
     */
    @McpTool(name = "news_consent_evidences", description = "Lists the evidences of the consents, by operative or "
            + "user profile.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, roles = "ADMIN", group = GROUP)
    public NewsConsentEvidencePageDto newsConsentEvidences(
            @McpToolParam(description = "The id of an operative.", required = false) final UUID operative,
            @McpToolParam(description = "The id of a user profile.", required = false) final UUID profile,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        return mapper.toPage(evidences.find(new NewsConsentEvidenceFilter(operative, profile),
                DcisMcpSupport.page(page, size), support.caller()));
    }

    /**
     * @param id   the id of the evidence.
     * @param held whether the evidence is held beyond its retention.
     * @return the id of the evidence.
     */
    @McpTool(name = "news_consent_evidence_hold", description = "Holds an evidence beyond its retention, or releases "
            + "the hold.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = "ADMIN", write = true, group = GROUP)
    public String newsConsentEvidenceHold(
            @McpToolParam(description = "The id of the evidence.") final UUID id,
            @McpToolParam(description = "True to hold, false to release.") final boolean held) {
        evidenceCommand.setHold(id, held, support.caller());
        return id.toString();
    }

    /**
     * @return the number of consents whose events are sent again.
     */
    @McpTool(name = "news_consent_repeat_all", description = "Sends the events of all consents again.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = "ADMIN", write = true, group = GROUP)
    public NewsConsentRepetitionDto newsConsentRepeatAll() {
        return new NewsConsentRepetitionDto(repeats.repeatAll(support.caller()));
    }

    private Operative require(final UUID id, final String faction) {
        return operatives.findByIdForRequest(id, faction).orElseThrow(() -> new OperativeNotFoundException(faction, id));
    }
}
