/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * The history of a catalog entry in the editorial admin API (ADR-025, ADR-066): its revisions and, as their sub-resource, the
 * changed values. The use case checks the editorial scope for the entry and for each state that it shows.
 */
@RestController
@RequestMapping(path = "/api/admin/catalog/{area}/{id}/history", produces = EditorialCatalogApiController.MEDIA_TYPE)
@RequiredArgsConstructor
public class EditorialHistoryApiController {
    /** The default size of a page. */
    static final int DEFAULT_PAGE_SIZE = 20;
    private static final CacheControl NO_STORE = CacheControl.noStore().cachePrivate();
    private final EditorialHistoryQuery history;
    private final EditorialAuthors authors;
    private final EditorialApiMapper mapper;

    /**
     * Lists the revisions of an entry.
     *
     * @param area           the category
     * @param id             the entry
     * @param page           the page, from zero on
     * @param size           the size of a page
     * @param authentication the editor
     * @return a page of the revisions, the newest first
     */
    @GetMapping
    public ResponseEntity<EditorialApiDtos.RevisionPage> revisions(
            @PathVariable String area, @PathVariable UUID id, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + DEFAULT_PAGE_SIZE) int size, Authentication authentication) {
        var found = history.revisions(area, id, page, size);
        String path = "/api/admin/catalog/" + area + "/" + id + "/history";
        return ResponseEntity.ok().cacheControl(NO_STORE).body(new EditorialApiDtos.RevisionPage(
                found.content().stream().map(revision -> mapper.toDto(revision,
                        authors.find(revision.actor(), authentication).map(UserProfile::getId).orElse(null), path)).toList(),
                page, size, found.total(), Math.ceilDiv(found.total(), size)));
    }

    /**
     * Compares the values before and after a revision.
     *
     * @param area     the category
     * @param id       the entry
     * @param revision the number of the revision
     * @return the changed fields
     */
    @GetMapping("/{revision}/changes")
    public ResponseEntity<EditorialApiDtos.Changes> changes(@PathVariable String area, @PathVariable UUID id,
                                                            @PathVariable long revision) {
        return ResponseEntity.ok().cacheControl(NO_STORE).body(mapper.toDto(history.changes(area, id, revision)));
    }
}
