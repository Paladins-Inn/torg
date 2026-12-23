/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.sample;

/** A use-case class that is not final, as the proxy needs. */
public class SampleService implements SampleQuery, SampleCommand, SampleLogin {
    @Override
    public String read() {
        return "read";
    }

    @Override
    public String write() {
        return "write";
    }

    @Override
    public String both() {
        return "both";
    }

    @Override
    public String signIn() {
        return "signIn";
    }

    /** A public method that no port declares. */
    public String helper() {
        return "helper";
    }
}
