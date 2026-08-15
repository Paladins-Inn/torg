/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.publishers;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import de.paladinsinn.drivethru.resource.DriveThruResource;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * A publisher from DriveThruRPG.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@NoArgsConstructor
@Getter
@Setter
@ToString(doNotUseGetters = true, includeFieldNames = true)
@EqualsAndHashCode(callSuper = false, onlyExplicitlyIncluded = true)
public class Publisher extends DriveThruResource {

    /** DriveThruRPG publisher id. */
    @JsonProperty("publishers_id")
    @EqualsAndHashCode.Include
    private int publisherId;

    /** DriveThruRPG publisher name. */
    @JsonProperty("publishers_name")
    private String publisherName;
}
