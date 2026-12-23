/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * Browser tooling of the UI tests (ADR-058): the headless Chromium ({@link de.paladinsinn.torg.core.test.ui.UiBrowser}),
 * the emulated devices ({@link de.paladinsinn.torg.core.test.ui.UiDevice}), the rules on a rendered page
 * ({@link de.paladinsinn.torg.core.test.ui.LayoutRules}), the screenshot writer for the user documentation
 * ({@link de.paladinsinn.torg.core.test.ui.UiScreenshots}), the identity provider
 * ({@link de.paladinsinn.torg.core.test.ui.OidcStandIn}) with its synthetic users
 * ({@link de.paladinsinn.torg.core.test.ui.Persona}), and the tag of the browser tests
 * ({@link de.paladinsinn.torg.core.test.ui.UiTest}).
 *
 * <p>These parts are tested only here (ADR-022); the applications use them but do not test them again.</p>
 */
package de.paladinsinn.torg.core.test.ui;
