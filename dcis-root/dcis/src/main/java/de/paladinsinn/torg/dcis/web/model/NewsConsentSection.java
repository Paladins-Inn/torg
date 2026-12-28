/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * The section "Core Earth News" of the detail page of an operative (ADR-041): whether the articles may name the
 * operative, and the actions of the viewer. Only the owner, ORGA, JUDGE, and ADMIN get it.
 *
 * @param granted     whether the consent exists.
 * @param since       the time of the consent; {@code null} without a consent.
 * @param declaration the version of the declaration that the handler confirmed; {@code null} without a consent.
 * @param grantUrl    the form of the consent, or of its renewal with a new declaration; {@code null} if the viewer may
 *                    not use it.
 * @param withdrawUrl the page of the withdrawal; {@code null} if the viewer may not withdraw, or without a consent.
 * @param evidenceUrl the evidences of the operative; {@code null} for everybody but an admin.
 * @author klenkes74
 * @since 4.2.0
 */
public record NewsConsentSection(boolean granted, String since, String declaration, String grantUrl, String withdrawUrl,
                                 String evidenceUrl) {
}
