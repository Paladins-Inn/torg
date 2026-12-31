/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.application.systeminformation.InvalidSystemInformationException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationAccessDeniedException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationConflictException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationNotFoundException;
import de.paladinsinn.torg.core.content.systeminformation.api.InvalidTimestampException;
import de.paladinsinn.torg.core.mcp.api.McpExceptionClassifier;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationJudgeConflictException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationSubjectNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.CampaignNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefExistsException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionInUseException;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionSlugTakenException;
import de.paladinsinn.torg.dcis.application.port.in.HistoryEntryNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDataException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.LegalEntryNotWrittenException;
import de.paladinsinn.torg.dcis.application.port.in.MissionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentDeclarationChangedException;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativePseudonymizedException;
import de.paladinsinn.torg.dcis.application.port.in.ReportNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UnknownCosmException;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.domain.model.Violation;

import java.util.List;
import java.util.Optional;

/**
 * Maps the exceptions of the DCIS use cases to the results of the MCP tools (ADR-070), like the REST API does with its
 * problem details: a missing or hidden object answers {@code not_found}, a refused caller {@code denied}, invalid data
 * {@code invalid} with the codes {@code field:code} of the violations, a concurrent change or a state that prevents
 * the change {@code conflict}, and a history entry that could not be written {@code unavailable}. The result carries
 * no message of an exception.
 */
public class DcisMcpExceptionClassifier implements McpExceptionClassifier {
    /** The violation of an argument that the REST API answers with 400. */
    static final String ARGUMENT = "argument";

    private static final List<Class<? extends Throwable>> NOT_FOUND = List.of(
            OperativeNotFoundException.class, UnknownFactionException.class, FactionNotFoundException.class,
            UnknownCosmException.class, MissionNotFoundException.class, BriefingNotFoundException.class,
            ReportNotFoundException.class, DebriefNotFoundException.class, NoteToOperativesNotFoundException.class,
            DecisionPointNotFoundException.class, ArbitrationNotFoundException.class,
            ArbitrationSubjectNotFoundException.class, CampaignNotFoundException.class,
            HistoryEntryNotFoundException.class, UserProfileNotFoundException.class,
            NewsConsentEvidenceNotFoundException.class, SystemInformationNotFoundException.class);

    private static final List<Class<? extends Throwable>> CONFLICT = List.of(
            ConcurrentChangeException.class, FactionSlugTakenException.class, FactionInUseException.class,
            OperativePseudonymizedException.class, NewsConsentDeclarationChangedException.class,
            ArbitrationJudgeConflictException.class, DebriefExistsException.class,
            SystemInformationConflictException.class);

    @Override
    public Optional<McpToolException> classify(final Throwable failure) {
        if (NOT_FOUND.stream().anyMatch(type -> type.isInstance(failure))) {
            return Optional.of(McpToolException.notFound());
        }
        if (CONFLICT.stream().anyMatch(type -> type.isInstance(failure))) {
            return Optional.of(McpToolException.conflict());
        }
        McpToolException result = switch (failure) {
            case OperativeAccessDeniedException _ -> McpToolException.denied();
            case SystemInformationAccessDeniedException _ -> McpToolException.denied();
            case LegalEntryNotWrittenException _ -> McpToolException.unavailable();
            case InvalidDataException invalid -> invalid(invalid.violationCodes());
            case InvalidOperativeException invalid -> invalid(invalid.violationCodes());
            case InvalidFactionException invalid -> invalid(invalid.violationCodes());
            case InvalidSystemInformationException invalid -> McpToolException.invalid(invalid.violations().stream()
                    .map(violation -> violation.field() + ":" + violation.code()).toArray(String[]::new));
            case InvalidTimestampException invalid -> McpToolException.invalid(invalid.field() + ":date-time");
            case IllegalArgumentException _ -> McpToolException.invalid(ARGUMENT);
            default -> null;
        };
        return Optional.ofNullable(result);
    }

    private static McpToolException invalid(final List<Violation> violations) {
        return McpToolException.invalid(violations.stream()
                .map(violation -> violation.field() + ":" + violation.code()).toArray(String[]::new));
    }
}
