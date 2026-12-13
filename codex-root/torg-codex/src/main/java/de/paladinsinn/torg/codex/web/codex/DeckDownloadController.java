/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.application.port.in.DeckArchiveFormat;
import de.paladinsinn.torg.codex.application.port.in.DeckArchivePlan;
import de.paladinsinn.torg.codex.application.port.in.DeckDownloadQuery;
import de.paladinsinn.torg.codex.application.port.in.DeckDownloadResult;
import de.paladinsinn.torg.codex.application.service.DeckArchiveAssembler;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/**
 * Serves on-the-fly, ownership-filtered deck archive downloads (ADR-032): the WebP and JPEG card
 * ZIPs and the Foundry VTT Standard Deck Format archive. The back image has no dedicated route --
 * it links directly to the existing {@code /gated/**} endpoint (ADR-031).
 *
 * <p>A plain {@code @Controller} (not {@code @RestController} -- rule W1 confines those to
 * {@code api.controller}) depending only on {@link DeckDownloadQuery} and
 * {@link DeckArchiveAssembler}; neither {@code GrantedAuthority} nor
 * {@code ProductOwnershipResolver} is ever touched here, so the single-ownership-mechanism rules
 * hold without a freeze-list entry.
 */
@Controller
@RequiredArgsConstructor
public class DeckDownloadController {

    private final DeckDownloadQuery downloadQuery;
    private final DeckArchiveAssembler archiveAssembler;

    @Timed(value = "torg.codex.web.page", extraTags = {"page", "deck-download"})
    @GetMapping("/decks/{slug}/cards-webp.zip")
    public ResponseEntity<StreamingResponseBody> downloadCardsWebp(@PathVariable final String slug) {
        return respond(slug, DeckArchiveFormat.CARDS_WEBP);
    }

    @Timed(value = "torg.codex.web.page", extraTags = {"page", "deck-download"})
    @GetMapping("/decks/{slug}/cards-jpg.zip")
    public ResponseEntity<StreamingResponseBody> downloadCardsJpg(@PathVariable final String slug) {
        return respond(slug, DeckArchiveFormat.CARDS_JPG);
    }

    @Timed(value = "torg.codex.web.page", extraTags = {"page", "deck-download"})
    @GetMapping("/decks/{slug}/foundry-sdf.zip")
    public ResponseEntity<StreamingResponseBody> downloadFoundrySdf(@PathVariable final String slug) {
        return respond(slug, DeckArchiveFormat.FOUNDRY_SDF);
    }

    private ResponseEntity<StreamingResponseBody> respond(final String slug, final DeckArchiveFormat format) {
        DeckDownloadResult result = downloadQuery.prepare(slug, format);
        return switch (result) {
            case DeckDownloadResult.Absent ignored -> ResponseEntity.notFound().build();
            case DeckDownloadResult.Denied ignored -> ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            case DeckDownloadResult.Ready ready -> stream(ready.plan());
        };
    }

    private ResponseEntity<StreamingResponseBody> stream(final DeckArchivePlan plan) {
        StreamingResponseBody body = out -> archiveAssembler.write(plan, out);
        return ResponseEntity.ok()
                .contentType(MediaType.valueOf("application/zip"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + plan.downloadFileName() + "\"")
                .cacheControl(CacheControl.noStore())
                .body(body);
    }
}
