/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.publishers;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import de.paladinsinn.drivethru.resource.DriveThruResource;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * A publisher resource from DriveThruRPG {@code /publishers/{publisherId}} ({@code PublisherAttributes}).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@NoArgsConstructor
@Getter
@Setter
@ToString(doNotUseGetters = true)
@EqualsAndHashCode(callSuper = false, onlyExplicitlyIncluded = true)
public class Publisher extends DriveThruResource {

    /** DriveThruRPG publisher id. */
    @JsonProperty("publisherId")
    @JsonAlias("publishers_id")
    @EqualsAndHashCode.Include
    private Integer publisherIdValue;

    /** DriveThruRPG publisher name. */
    @JsonProperty("name")
    @JsonAlias("publishers_name")
    private String publisherName;

    /** URL-friendly publisher slug. */
    @JsonProperty("slug")
    private String slug;

    /** Relative publisher thumbnail image path. */
    @JsonProperty("thumbnail")
    private String thumbnail;

    @JsonIgnore
    public int getPublisherId() {
        return publisherIdValue != null ? publisherIdValue : 0;
    }

    @JsonIgnore
    public void setPublisherId(final int publisherId) {
        this.publisherIdValue = publisherId;
    }
}
