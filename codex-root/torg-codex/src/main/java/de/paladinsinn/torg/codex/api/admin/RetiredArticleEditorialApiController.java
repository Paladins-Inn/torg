/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.admin;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Retired write operations of the editorial API for articles (ADR-045). Articles ship as Markdown files with the
 * application since 1.3.1, so creating, changing or validating an article through {@code /api/admin/catalog/articles}
 * is no longer possible. The deprecated operations stay documented until their sunset and answer {@code 410 Gone}
 * with the {@code Deprecation} (RFC 9745) and {@code Sunset} (RFC 8594) headers. The literal path takes precedence
 * over the generic {@code {area}} mapping; reading an article area answers {@code 404} like any unknown area.
 */
@RestController
@RequestMapping(path = "/api/admin/catalog/articles", produces = EditorialCatalogApiController.MEDIA_TYPE)
public class RetiredArticleEditorialApiController {
    /** Date the operations became deprecated (2026-12-15T00:00:00Z) as an RFC 9745 structured-field date. */
    static final String DEPRECATION = "@1797292800";
    /** Date after which the operations may be removed from the contract. */
    static final String SUNSET = "Tue, 15 Jun 2027 00:00:00 GMT";
    static final String MESSAGE = "Articles are no longer edited through the editorial API; "
            + "they ship as files with the application.";

    /**
     * Retired creation of an article.
     *
     * @return {@code 410 Gone}
     */
    @PostMapping
    public ResponseEntity<EditorialApiDtos.Problem> create() {
        return gone();
    }

    /**
     * Retired update of an article. The path keeps the variable {@code id}: a wildcard {@code /*} would rank below the
     * generic mapping {@code {area}/{id}} and lose the {@code 410}.
     *
     * @param id the id of the article, which the retired operation ignores
     * @return {@code 410 Gone}
     */
    @PatchMapping("/{id}")
    @SuppressWarnings("unused")
    public ResponseEntity<EditorialApiDtos.Problem> update(@PathVariable("id") final String id) {
        return gone();
    }

    /**
     * Retired draft validation of an article.
     *
     * @return {@code 410 Gone}
     */
    @PostMapping("/drafts")
    public ResponseEntity<EditorialApiDtos.Problem> draft() {
        return gone();
    }

    private static ResponseEntity<EditorialApiDtos.Problem> gone() {
        return ResponseEntity.status(HttpStatus.GONE)
                .header("Deprecation", DEPRECATION)
                .header("Sunset", SUNSET)
                .cacheControl(CacheControl.noStore().cachePrivate())
                .contentType(MediaType.parseMediaType(EditorialCatalogApiController.MEDIA_TYPE))
                .body(new EditorialApiDtos.Problem("gone", MESSAGE, List.of()));
    }
}
