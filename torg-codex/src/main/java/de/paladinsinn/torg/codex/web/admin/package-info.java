/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * Reserved inbound web-adapter surface for the future Torg Codex administrative
 * catalog-maintenance interface ({@code /admin/**}, FR-019, ADR-020).
 *
 * <p>Strictly isolated from {@code de.paladinsinn.torg.codex.web.codex}: uses its own
 * JTE layout shell ({@code admin/layout/page.jte}), stylesheet ({@code /themes/admin/admin.css}),
 * and future OIDC/RBAC security chain (ADR-007). Enforced by {@code WebUiSurfaceSeparationArchitectureTest}.
 */
package de.paladinsinn.torg.codex.web.admin;
