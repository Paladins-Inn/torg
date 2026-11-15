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

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Paginated JSON:API collection document ({@code links}, {@code meta}, {@code data}, {@code included}).
 *
 * @param <A> item attributes type
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@NoArgsConstructor
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true)
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class JsonApiCollectionDocument<A> {

    @ToString.Include
    private JsonApiLinks links;

    @ToString.Include
    private JsonApiMeta meta;

    @EqualsAndHashCode.Include
    private List<JsonApiResource<A>> data;

    private List<JsonApiResource<Map<String, Object>>> included;

    @JsonIgnore
    public List<A> getAttributesList() {
        if (data == null) {
            return List.of();
        }
        return data.stream()
                .filter(Objects::nonNull)
                .map(JsonApiResource::getAttributes)
                .filter(Objects::nonNull)
                .toList();
    }
}
