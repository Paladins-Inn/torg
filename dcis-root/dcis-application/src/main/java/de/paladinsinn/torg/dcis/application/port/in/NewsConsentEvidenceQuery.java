/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentEvidence;

/**
 * Driving port: the evidences of the consents to the naming of operatives in Core Earth News (ADR-041). Only
 * {@code ADMIN} reads them.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public interface NewsConsentEvidenceQuery {
    /**
     * @param filter  the search.
     * @param request the requested page.
     * @param caller  the caller; must be an admin.
     * @return a page of the evidences, the latest consent first.
     * @throws OperativeAccessDeniedException if the caller is no admin.
     */
    Page<NewsConsentEvidence> find(NewsConsentEvidenceFilter filter, PageRequest request, OperativeCaller caller);
}
