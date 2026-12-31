/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import de.paladinsinn.torg.codex.api.security.CodexMcpCallers;
import de.paladinsinn.torg.codex.application.port.in.CatalogRepeatCommand;
import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import org.springframework.ai.mcp.annotation.McpTool;

/**
 * Sends the catalog events again (ADR-003, ADR-025, ADR-070): chief editors and administrators may do it, like on the
 * page {@code /admin/catalog-events}. The use case checks the permission again.
 */
public class CodexCatalogEventTools {
    private final CatalogRepeatCommand repeat;

    /**
     * @param repeat sends the catalog events again.
     */
    public CodexCatalogEventTools(final CatalogRepeatCommand repeat) {
        this.repeat = repeat;
    }

    /**
     * @return the number of events sent again.
     */
    @McpTool(name = "catalog_events_resend", description = "Sends the events of the catalogue again to the other"
            + " systems, for example after a recovery of the DCIS.",
            annotations = @McpTool.McpAnnotations(title = "Send the catalogue events again", readOnlyHint = false,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.CHIEF_EDITOR_OR_ADMIN, write = true)
    public CodexMcpResults.Sent catalogEventsResend() {
        return new CodexMcpResults.Sent(repeat.repeatAll());
    }
}
