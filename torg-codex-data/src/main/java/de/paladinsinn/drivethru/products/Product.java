/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.products;

import com.fasterxml.jackson.annotation.JsonProperty;

import de.paladinsinn.drivethru.resource.DriveThruResource;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;
import lombok.extern.jackson.Jacksonized;

/**
 * A product from DriveThruRPG.
 */
@Jacksonized
@SuperBuilder(toBuilder = true, setterPrefix = "")
@RequiredArgsConstructor
@Getter
@ToString(doNotUseGetters = true, includeFieldNames = true, onlyExplicitlyIncluded = true)
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class Product extends DriveThruResource {

    @JsonProperty("products_id")
    @ToString.Include
    @EqualsAndHashCode.Include
    private final int productsId;

    @JsonProperty("products_name")
    @ToString.Include
    private final String productsName;

    @JsonProperty("publishers_id")
    private final int publisherId;

    @JsonProperty("publishers_name")
    @ToString.Include
    private final String publisherName;

    @JsonProperty("cover_url")
    @ToString.Include
    private final String coverURL;

    @JsonProperty("products_thumbnail")
    private final String thumbnail;

    @JsonProperty("products_thumbnail100")
    private final String thumbnail100;

    @JsonProperty("products_thumbnail80")
    private final String thumbnail80;

    @JsonProperty("products_thumbnail40")
    private final String thumbnail40;
}

