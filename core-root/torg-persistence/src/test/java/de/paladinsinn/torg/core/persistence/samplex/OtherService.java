/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.samplex;

import de.paladinsinn.torg.core.persistence.sample.SampleQuery;

/** A class in a package that only starts like the configured one: it is no candidate. */
public class OtherService implements SampleQuery {
    @Override
    public String read() {
        return "other";
    }

    @Override
    public String both() {
        return "other";
    }
}
