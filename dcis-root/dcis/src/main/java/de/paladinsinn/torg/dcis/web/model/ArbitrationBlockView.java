/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * One entry of the arbitration-blocklist (ADR-060) on the detail page.
 *
 * @param first     the id of the user profile with the smaller id.
 * @param second    the id of the other user profile.
 * @param firstName  the name of the first user, or the translated text for a deactivated profile.
 * @param secondName the name of the second user, or the translated text for a deactivated profile.
 * @param removable whether the user may remove the entry: a judge or an admin, and no judge who is a party.
 * @param startUrl  the form that starts an arbitration about the entry; {@code null} if the user may not start one.
 */
public record ArbitrationBlockView(String first, String second, String firstName, String secondName,
                                   boolean removable, String startUrl) {
}
