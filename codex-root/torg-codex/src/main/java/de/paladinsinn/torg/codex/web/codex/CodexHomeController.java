/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.application.port.in.CodexOverviewQuery;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import io.micrometer.core.annotation.Timed;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Inbound reader UI controller serving the landing overview page {@code GET /} (FR-001, FR-015).
 */
@Controller
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CodexHomeController {

    private final CodexOverviewQuery overviewQuery;
    private final CodexViewMapper viewMapper;

    @Timed(value = "torg.codex.web.page", extraTags = {"page", "home"})
    @GetMapping("/")
    public String home(
            final Authentication authentication,
            final HttpServletResponse response,
            final Model model) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "private, no-store");
        model.addAttribute("model", viewMapper.toHomeViewModel(overviewQuery.loadOverview(), authentication));
        return "codex/pages/home";
    }
}
