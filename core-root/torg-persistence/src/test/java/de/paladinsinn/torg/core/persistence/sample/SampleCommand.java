/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.sample;

/** A driving port that writes. */
public interface SampleCommand {
    String write();

    String both();

    /** A method with a default body, as ports have them. */
    default String writeDefault() {
        return write();
    }
}
