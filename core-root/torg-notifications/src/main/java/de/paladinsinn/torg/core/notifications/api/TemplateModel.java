/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

/**
 * Marks the typed parameter of a message template. Each message template declares one record that implements this
 * interface; JTE checks the template against the record at build time.
 */
public interface TemplateModel {
}
