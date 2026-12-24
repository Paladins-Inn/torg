/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * The submitted fields of the create and edit form. XP is kept as text so that a typing error is reported in the form
 * instead of failing the request.
 *
 * @param name        the name.
 * @param cosm        the cosm slug.
 * @param occupation  the occupation.
 * @param portraitUrl the portrait URL (used when no file is uploaded).
 * @param description the description.
 * @param xp          the XP (ORGA/ADMIN only).
 * @param notes        the internal notes (ORGA/ADMIN only).
 * @param historyEntry the text of the history entry of the change; blank for the default text (ADR-053).
 * @param version      the version the edit form was opened with, carried back hidden and never shown (to-do 37);
 *                     blank for a new operative.
 */
public record OperativeFormInput(
        String name,
        String cosm,
        String occupation,
        String portraitUrl,
        String description,
        String xp,
        String notes,
        String historyEntry,
        String version
) {
}
