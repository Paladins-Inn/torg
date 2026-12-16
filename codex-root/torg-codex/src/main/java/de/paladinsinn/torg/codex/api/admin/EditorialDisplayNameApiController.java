/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialDisplayNames;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Editor display names in the admin API (FR-017, FR-018; {@code listEditorialEditors} and
 * {@code renameEditorialEditor} in {@code admin-catalog.openapi.yaml}). Every editor lists and renames themselves, the
 * chief editor lists and renames every active editor; a foreign rename by a non-chief editor answers {@code 403}, a
 * blank or duplicate name {@code 422} with a {@code displayName} diagnostic. It shares all rules with the admin
 * browser through {@link EditorialDisplayNames} and never exposes issuers or subjects.
 */
@RestController
@RequestMapping(path = "/api/admin/editors", produces = EditorialCatalogApiController.MEDIA_TYPE)
@RequiredArgsConstructor
public class EditorialDisplayNameApiController {
    private static final CacheControl NO_STORE = CacheControl.noStore().cachePrivate();
    private final EditorialDisplayNames names;
    private final EditorialApiMapper mapper;

    @GetMapping
    public ResponseEntity<EditorialApiDtos.Editors> editors() {
        return ResponseEntity.ok().cacheControl(NO_STORE)
                .body(new EditorialApiDtos.Editors(mapper.toEditorDtos(names.editors())));
    }

    @PutMapping(path = "/{id}/display-name", consumes = EditorialCatalogApiController.MEDIA_TYPE)
    public ResponseEntity<EditorialApiDtos.Editor> rename(@PathVariable UUID id,
                                                          @RequestBody EditorialApiDtos.DisplayNameChange change) {
        return ResponseEntity.ok().cacheControl(NO_STORE).body(mapper.toDto(names.rename(id, change.displayName())));
    }
}
