/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.resource;

import java.io.Serializable;

import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import lombok.extern.jackson.Jacksonized;

/**
 * Base class for all DriveThruRPG API resources.
 */
@Jacksonized
@SuperBuilder(toBuilder = true, setterPrefix = "")
@NoArgsConstructor
public class DriveThruResource implements Serializable {
}

