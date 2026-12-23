/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.sample.inner;

import de.paladinsinn.torg.core.persistence.sample.SampleQuery;

/** A use-case class in a sub-package of the configured package. */
public class InnerSampleService implements SampleQuery {
    @Override
    public String read() {
        return "inner";
    }

    @Override
    public String both() {
        return "inner";
    }
}
