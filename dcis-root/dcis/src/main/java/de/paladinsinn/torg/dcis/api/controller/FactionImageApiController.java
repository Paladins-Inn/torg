/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.api.dto.FactionDetailDto;
import de.paladinsinn.torg.dcis.api.dto.FactionImageWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.FactionApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageChange;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * The images of a faction as sub-resources of the faction resource (ADR-006, ADR-042, ADR-043):
 * {@code /api/faction/{id}/images/{kind}} with the kinds {@code logo}, {@code favicon}, and {@code symbol}. A client
 * uploads a file to the shared image function ({@code POST /api/images}) and attaches it by its id, or gives the https
 * URL of an image on another website, which the server downloads once and stores as a copy. Reading is part of the
 * faction ({@code GET /api/faction/{id}}). Only {@code ORGA} and {@code ADMIN} change the images, so the answers carry
 * the source URLs of imported images, which no other caller sees.
 */
@RestController
@RequestMapping(
        value = FactionApiController.BASE,
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class FactionImageApiController {
    /** The image of a faction addressed by its UUID. */
    static final String BY_ID = FactionApiController.BY_ID + "/images/{kind:logo|favicon|symbol}";
    /** The image of a faction addressed by its slug. */
    static final String BY_SLUG = FactionApiController.BY_SLUG + "/images/{kind:logo|favicon|symbol}";

    private final FactionImageCommand command;
    private final FactionApiMapper mapper;
    private final OperativeCallerFactory callers;
    private final MessageLocalizer t;

    /**
     * @param id             the id of the faction.
     * @param kind           the image.
     * @param body           the image: an uploaded image, an https URL, or only the alternative text.
     * @param authentication the caller.
     * @return the changed faction.
     */
    @PutMapping(value = BY_ID, consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public FactionDetailDto put(@PathVariable final UUID id, @PathVariable final String kind,
                                @RequestBody final FactionImageWriteDto body, final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        return mapper.toDetail(command.changeImages(id, List.of(change(kind, body)), body.historyEntry(), caller), t,
                true);
    }

    /**
     * @param slug           the slug of the faction.
     * @param kind           the image.
     * @param body           the image: an uploaded image, an https URL, or only the alternative text.
     * @param authentication the caller.
     * @return the changed faction.
     */
    @PutMapping(value = BY_SLUG, consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public FactionDetailDto putBySlug(@PathVariable final String slug, @PathVariable final String kind,
                                      @RequestBody final FactionImageWriteDto body,
                                      final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        return mapper.toDetail(command.changeImagesBySlug(slug, List.of(change(kind, body)), body.historyEntry(),
                caller), t, true);
    }

    /**
     * @param id             the id of the faction.
     * @param kind           the image.
     * @param historyEntry   the text of the history entry; absent for the default text.
     * @param authentication the caller.
     * @return 204.
     */
    @DeleteMapping(BY_ID)
    public ResponseEntity<Void> delete(@PathVariable final UUID id, @PathVariable final String kind,
                                       @RequestParam(required = false) final String historyEntry,
                                       final Authentication authentication) {
        command.changeImages(id, List.of(FactionImageChange.remove(kind(kind))), historyEntry,
                callers.from(authentication));
        return ResponseEntity.noContent().build();
    }

    /**
     * @param slug           the slug of the faction.
     * @param kind           the image.
     * @param historyEntry   the text of the history entry; absent for the default text.
     * @param authentication the caller.
     * @return 204.
     */
    @DeleteMapping(BY_SLUG)
    public ResponseEntity<Void> deleteBySlug(@PathVariable final String slug, @PathVariable final String kind,
                                             @RequestParam(required = false) final String historyEntry,
                                             final Authentication authentication) {
        command.changeImagesBySlug(slug, List.of(FactionImageChange.remove(kind(kind))), historyEntry,
                callers.from(authentication));
        return ResponseEntity.noContent().build();
    }

    /** Both an uploaded image and a URL are a malformed request: the client must choose one. */
    static FactionImageChange change(final String kind, final FactionImageWriteDto body) {
        FactionImageKind image = kind(kind);
        if (body.imageId() != null && body.sourceUrl() != null) {
            throw new IllegalArgumentException("Either imageId or sourceUrl, not both.");
        }
        if (body.imageId() != null) {
            return FactionImageChange.attach(image, body.imageId(), body.alt());
        }
        if (body.sourceUrl() != null) {
            return FactionImageChange.importFrom(image, body.sourceUrl(), body.alt());
        }
        return FactionImageChange.keep(image, body.alt());
    }

    private static FactionImageKind kind(final String kind) {
        return FactionImageKind.ofSlug(kind).orElseThrow(() -> new IllegalArgumentException("Unknown image: " + kind));
    }
}
