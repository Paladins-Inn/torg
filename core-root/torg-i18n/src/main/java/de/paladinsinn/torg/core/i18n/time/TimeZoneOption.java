/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

/**
 * An entry of the time zone select.
 *
 * @param id    the IANA zone id, the value of the option.
 * @param label the text of the option.
 */
public record TimeZoneOption(String id, String label) {
}
