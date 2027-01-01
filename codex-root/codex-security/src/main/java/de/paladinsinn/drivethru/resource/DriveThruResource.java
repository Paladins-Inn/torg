/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.resource;

import java.io.Serial;
import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.NoArgsConstructor;

/**
 * Base class for all DriveThruRPG API resources.
 *
 * <p>The session token ({@code DrivethruToken}) extends it, so its fixed {@code serialVersionUID} is part of the
 * serialized session (ADR-027).</p>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@NoArgsConstructor
public class DriveThruResource implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
