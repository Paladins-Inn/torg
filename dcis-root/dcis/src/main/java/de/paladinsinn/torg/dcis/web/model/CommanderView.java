/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * The page of a commander.
 *
 * @param frame      the layout data.
 * @param name       the name of the user profile of the commander.
 * @param own        whether the reader is the commander.
 * @param activities the briefings and reports of the commander.
 */
public record CommanderView(Frame frame, String name, boolean own, ActivityListView activities) {
}
