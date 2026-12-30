/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.controller;

import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Request handling that the controllers of the lists and groups share.
 */
final class CatalogControllerSupport {

    private CatalogControllerSupport() {
    }

    /**
     * Reads the summaries of all entries, or of the entries of one cosm.
     *
     * @param query     the restricted catalog query
     * @param cosm      the cosm filter, or {@code null}
     * @param toSummary maps an entry to its summary DTO
     * @return the summaries
     */
    static <T extends ProductBoundEntry, S> List<S> summaries(final RestrictedCatalogQuery<T> query,
                                                              final String cosm,
                                                              final Function<? super T, S> toSummary) {
        final var results = cosm != null ? query.findByCosm(cosm) : query.findAll();
        return results.stream().map(toSummary).toList();
    }

    /**
     * Reads one entry with the censoring of the current user.
     *
     * @param query         the restricted catalog query
     * @param id            the entry id
     * @param censor        creates the censor of the current user
     * @param responses     maps the access result to the response
     * @param toDetail      maps a granted entry to its detail DTO
     * @return the response
     */
    static <T extends ProductBoundEntry, D> ResponseEntity<?> detail(
            final RestrictedCatalogQuery<T> query, final UUID id, final Supplier<Censor> censor,
            final CatalogAccessResponses responses, final BiFunction<? super T, Censor, D> toDetail) {
        final Censor current = censor.get();
        return responses.toResponse(query.findById(id), entry -> toDetail.apply(entry, current));
    }
}
