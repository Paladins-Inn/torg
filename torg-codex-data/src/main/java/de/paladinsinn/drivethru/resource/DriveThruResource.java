/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.resource;

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.NoArgsConstructor;

/**
 * Base class for all DriveThruRPG API resources.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@NoArgsConstructor
public class DriveThruResource implements Serializable {
}
