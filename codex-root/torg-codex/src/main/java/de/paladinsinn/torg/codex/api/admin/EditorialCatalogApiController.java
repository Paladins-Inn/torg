/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Editorial admin API (ADR-006, ADR-008, ADR-025) for search, field descriptors, choices, record source,
 * creation, revision-checked updates and non-rendering draft validation of all 17 categories
 * ({@link EditorialDeletionApiController} deletes factions). Collection
 * memberships are typed relationship fields on both sides, including the {@code lists} of spells, miracles and
 * powers and the single {@code group} of perks (FR-019): {@code /choices?purpose=relationship&field=…} lists the
 * eligible targets and {@code relationships} in a change carries UUID add/remove deltas, checked with the same rules
 * on every operation. It shares all rules with the admin browser through {@link EditorialCatalog}; it never renders
 * drafts or accepts simulated reader ownership.
 */
@RestController
@RequestMapping(path = "/api/admin/catalog/{area}", produces = EditorialCatalogApiController.MEDIA_TYPE)
@RequiredArgsConstructor
public class EditorialCatalogApiController {
    /** Versioned vendor media type of the editorial API (IANA PEN 33132). */
    public static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final Pattern STRONG_ETAG = Pattern.compile("\"(0|[1-9][0-9]{0,18})\"");
    private static final CacheControl NO_STORE = CacheControl.noStore().cachePrivate();
    private final EditorialCatalog catalog;
    private final EditorialApiMapper mapper;

    @GetMapping
    public ResponseEntity<EditorialApiDtos.Results> search(
            @PathVariable String area, @RequestParam(name = "q", required = false) String query,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "" + EditorialCatalog.DEFAULT_PAGE_SIZE) int limit) {
        return ResponseEntity.ok().cacheControl(NO_STORE).body(mapper.toDto(catalog.search(area, query, offset, limit)));
    }

    @GetMapping("/fields")
    public ResponseEntity<List<EditorialApiDtos.Field>> fields(
            @PathVariable String area, @RequestParam(required = false) UUID record) {
        return ResponseEntity.ok().cacheControl(NO_STORE).body(mapper.toFieldDtos(catalog.fields(area, record)));
    }

    @PostMapping(consumes = MEDIA_TYPE)
    public ResponseEntity<EditorialApiDtos.Record> create(@PathVariable String area,
                                                          @RequestBody Map<String, Object> body) {
        var record = catalog.create(area, mapper.change(body));
        URI location = URI.create("/api/admin/catalog/" + record.summary().area() + "/" + record.summary().id());
        return ResponseEntity.created(location).cacheControl(NO_STORE).eTag("\"" + record.revision() + "\"")
                .body(mapper.toDto(record));
    }

    @GetMapping("/choices")
    public ResponseEntity<EditorialApiDtos.Results> choices(
            @PathVariable String area, @RequestParam String purpose, @RequestParam(required = false) UUID record,
            @RequestParam(required = false) String field, @RequestParam(name = "q", required = false) String query,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "" + EditorialCatalog.DEFAULT_PAGE_SIZE) int limit) {
        var choice = new EditorialCatalog.ChoiceQuery(purpose(purpose), record, field, query, offset, limit);
        return ResponseEntity.ok().cacheControl(NO_STORE).body(mapper.toDto(catalog.choices(area, choice)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EditorialApiDtos.Record> read(@PathVariable String area, @PathVariable UUID id) {
        return record(catalog.read(area, id));
    }

    @PatchMapping(path = "/{id}", consumes = MEDIA_TYPE)
    public ResponseEntity<EditorialApiDtos.Record> update(
            @PathVariable String area, @PathVariable UUID id,
            @RequestHeader(name = "If-Match", required = false) String ifMatch,
            @RequestBody Map<String, Object> body) {
        return record(catalog.update(area, id, revision(ifMatch), mapper.change(body)));
    }

    /** The expected revision of a write; a write without one is refused, and an unknown form is stale. */
    static long revision(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank()) {
            throw new EditorialApiErrors.MissingRevisionException();
        }
        var matcher = STRONG_ETAG.matcher(ifMatch.strip());
        if (!matcher.matches()) {
            throw EditorialCatalogException.stale();
        }
        return Long.parseLong(matcher.group(1));
    }

    @PostMapping(path = "/drafts", consumes = MEDIA_TYPE)
    public ResponseEntity<EditorialApiDtos.Valid> draft(@PathVariable String area,
                                                        @RequestBody Map<String, Object> body) {
        var draft = mapper.draft(body);
        catalog.validate(area, draft.record(), draft.change());
        return ResponseEntity.ok().cacheControl(NO_STORE).body(new EditorialApiDtos.Valid(true));
    }

    private static EditorialCatalog.Purpose purpose(String purpose) {
        return Arrays.stream(EditorialCatalog.Purpose.values())
                .filter(candidate -> candidate.name().toLowerCase(Locale.ROOT).replace('_', '-').equals(purpose))
                .findFirst().orElseThrow(() -> EditorialCatalogException.invalid(List.of(new EditorialCatalog.Issue(
                        "purpose", "choice", "Use assignment, drm-marker, codex-link or relationship."))));
    }

    private ResponseEntity<EditorialApiDtos.Record> record(EditorialCatalog.Record record) {
        return ResponseEntity.ok().cacheControl(NO_STORE).eTag("\"" + record.revision() + "\"").body(mapper.toDto(record));
    }
}
