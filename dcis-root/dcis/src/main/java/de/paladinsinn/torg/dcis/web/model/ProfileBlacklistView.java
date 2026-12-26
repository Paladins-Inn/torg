/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;

import java.util.List;

/**
 * The Blacklist tab of a user profile (ADR-056, ADR-064), for the viewers who manage the profile.
 *
 * @param t       the localizer for every visible text.
 * @param blocked the names of the blocked profiles; a profile the viewer may not see shows as hidden.
 * @param editUrl the form of the blacklist.
 */
public record ProfileBlacklistView(MessageLocalizer t, List<String> blocked, String editUrl) {
}
