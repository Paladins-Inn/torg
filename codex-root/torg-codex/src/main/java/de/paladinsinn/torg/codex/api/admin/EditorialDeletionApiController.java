/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Deletes factions through the editorial admin API (ADR-025, ADR-043). The factions are the only category that editors
 * can delete, so the operation exists only for them; every other category answers {@code 405}.
 */
@RestController
@RequestMapping(path = EditorialDeletionApiController.PATH, produces = EditorialCatalogApiController.MEDIA_TYPE)
@RequiredArgsConstructor
public class EditorialDeletionApiController {
    static final String PATH = "/api/admin/catalog/factions";
    private static final String AREA = "factions";
    private final EditorialCatalog catalog;

    /**
     * Deletes a faction softly.
     *
     * @param id      the id of the faction
     * @param ifMatch the strong ETag of the faction as it was read
     * @return {@code 204} without a body
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable final UUID id,
                                       @RequestHeader(name = "If-Match", required = false) final String ifMatch) {
        catalog.delete(AREA, id, EditorialCatalogApiController.revision(ifMatch));
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore().cachePrivate()).build();
    }
}
