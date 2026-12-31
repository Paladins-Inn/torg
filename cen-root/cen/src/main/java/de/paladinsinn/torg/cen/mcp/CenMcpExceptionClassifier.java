/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.application.port.in.ArticleNotFoundException;
import de.paladinsinn.torg.cen.application.port.in.ConcurrentArticleChangeException;
import de.paladinsinn.torg.cen.domain.ArticleRuleException;
import de.paladinsinn.torg.core.application.image.InvalidImageException;
import de.paladinsinn.torg.core.application.image.RemoteImageImportException;
import de.paladinsinn.torg.core.application.systeminformation.InvalidSystemInformationException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationAccessDeniedException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationConflictException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationNotFoundException;
import de.paladinsinn.torg.core.content.systeminformation.api.InvalidTimestampException;
import de.paladinsinn.torg.core.mcp.api.McpExceptionClassifier;
import de.paladinsinn.torg.core.mcp.api.McpToolException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Maps the exceptions of the use cases of Core Earth News to the results of the MCP tools (ADR-070), like the pages
 * answer them: a missing article or one outside the scope of the editor answers {@code not_found}; a concurrent change
 * and a state that prevents the change answer {@code conflict}; a broken rule of an article answers {@code invalid} with
 * its code and, for a missing consent, the operatives as {@code operative:<id>}; a refused image answers {@code invalid}
 * with {@code image} or {@code url:<reason>}. The result carries no message of an exception.
 */
public class CenMcpExceptionClassifier implements McpExceptionClassifier {
    /** The violation of an argument that a page answers with 400. */
    static final String ARGUMENT = "argument";
    /** The violation of an image that the image function refused. */
    static final String IMAGE = "image";

    @Override
    public Optional<McpToolException> classify(final Throwable failure) {
        McpToolException result = switch (failure) {
            case ArticleNotFoundException _ -> McpToolException.notFound();
            case SystemInformationNotFoundException _ -> McpToolException.notFound();
            case ConcurrentArticleChangeException _ -> McpToolException.conflict();
            case SystemInformationConflictException _ -> McpToolException.conflict();
            case SystemInformationAccessDeniedException _ -> McpToolException.denied();
            case ArticleRuleException rule -> rule(rule);
            case InvalidSystemInformationException invalid -> McpToolException.invalid(invalid.violations().stream()
                    .map(violation -> violation.field() + ":" + violation.code()).toArray(String[]::new));
            case InvalidTimestampException invalid -> McpToolException.invalid(invalid.field() + ":date-time");
            case InvalidImageException _ -> McpToolException.invalid(IMAGE);
            case RemoteImageImportException refused ->
                    McpToolException.invalid("url:" + refused.getReason().name().toLowerCase(Locale.ROOT));
            case IllegalArgumentException _ -> McpToolException.invalid(ARGUMENT);
            default -> null;
        };
        return Optional.ofNullable(result);
    }

    private static McpToolException rule(final ArticleRuleException rule) {
        if (ArticleRuleException.STATE.equals(rule.getCode())) {
            return McpToolException.conflict();
        }
        List<String> violations = new ArrayList<>();
        violations.add(rule.getCode());
        rule.getOperatives().forEach(operative -> violations.add("operative:" + operative.id()));
        return McpToolException.invalid(violations.toArray(String[]::new));
    }
}
