/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.resource;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * JSON:API pagination links returned by DriveThruRPG collection endpoints.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@NoArgsConstructor
@Getter
@Setter
@ToString
@EqualsAndHashCode
public class JsonApiLinks {

    private String self;
    private String first;
    private String last;
    private String prev;
    private String next;

    @JsonIgnore
    public boolean hasNext() {
        return next != null && !next.isBlank();
    }
}
