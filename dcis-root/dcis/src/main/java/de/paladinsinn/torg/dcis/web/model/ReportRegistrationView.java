/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The narrow page of a report that the reader may not read: the data of the registration view and the forms to
 * register or unregister the own operatives (faction-participation).
 *
 * @param frame        the layout data.
 * @param id           the id of the report.
 * @param name         the name of the report.
 * @param faction      the translated faction.
 * @param date         the formatted date.
 * @param commander    the commander; {@code null} if the reader may not see it.
 * @param commanderUrl the page of the commander; {@code null} without commander.
 * @param registerable the own operatives that can be registered now.
 * @param other        the other active operatives of the reader: they are registered already, or their registration
 *                     was declined; the form removes a registration.
 * @param teamUrl      the base of the team actions.
 * @param errors       the translated errors of a registration.
 * @param listUrl      the list page.
 */
public record ReportRegistrationView(
        Frame frame,
        String id,
        String name,
        String faction,
        String date,
        String commander,
        String commanderUrl,
        List<Option> registerable,
        List<Option> other,
        String teamUrl,
        List<String> errors,
        String listUrl
) {
}
