/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.products;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import de.paladinsinn.drivethru.resource.DriveThruResource;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * A product from DriveThruRPG.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@NoArgsConstructor
@Getter
@Setter
@ToString(doNotUseGetters = true, includeFieldNames = true, onlyExplicitlyIncluded = true)
@EqualsAndHashCode(callSuper = false, onlyExplicitlyIncluded = true)
public class Product extends DriveThruResource {

    @JsonProperty("products_id")
    @ToString.Include
    @EqualsAndHashCode.Include
    private int productsId;

    @JsonProperty("products_name")
    @ToString.Include
    private String productsName;

    @JsonProperty("publishers_id")
    private int publisherId;

    @JsonProperty("publishers_name")
    @ToString.Include
    private String publisherName;

    @JsonProperty("cover_url")
    @ToString.Include
    private String coverURL;

    @JsonProperty("products_thumbnail")
    private String thumbnail;

    @JsonProperty("products_thumbnail100")
    private String thumbnail100;

    @JsonProperty("products_thumbnail80")
    private String thumbnail80;

    @JsonProperty("products_thumbnail40")
    private String thumbnail40;
}
