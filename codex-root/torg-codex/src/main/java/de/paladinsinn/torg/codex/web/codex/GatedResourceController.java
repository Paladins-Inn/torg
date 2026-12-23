/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.application.port.out.CallerProductsPort;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.regex.Pattern;

/**
 * Serves publication-gated binary assets (e.g. card/item artwork) from
 * {@code src/main/resources/gated/<slug>/...}, which Spring Boot does not expose as a static
 * resource directory.
 *
 * <p>Ownership is decided exclusively through {@link CallerProductsPort}, the single
 * {@code ROLE_<codex-id>}-authority mechanism constitution Principle V requires for all content
 * censoring; no parallel ownership check is introduced here (ADR-031). The {@code slug} path
 * segment is the publication's {@code codexId}, matching the directory name under {@code gated/}.
 */
@Controller
@RequiredArgsConstructor
public class GatedResourceController {

    private static final String BASE_PATH = "gated/";
    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9-]+$");
    // Possessive quantifiers keep the match free of recursion, so a long path cannot overflow the stack.
    private static final Pattern RELATIVE_PATH_PATTERN = Pattern.compile("^(?:/[a-z0-9][a-z0-9_-]*+)++\\.webp$");

    private final CallerProductsPort callerProductsPort;

    @GetMapping("/gated/{slug}/{*relativePath}")
    public ResponseEntity<Resource> serveGatedAsset(
            @PathVariable final String slug,
            @PathVariable final String relativePath) {
        if (!SLUG_PATTERN.matcher(slug).matches() || !RELATIVE_PATH_PATTERN.matcher(relativePath).matches()) {
            return ResponseEntity.notFound().build();
        }
        if (!callerProductsPort.current().codexIds().contains(slug)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        Resource resource = new ClassPathResource(BASE_PATH + slug + relativePath);
        if (!resource.exists() || !resource.isReadable()) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok()
                .contentType(MediaType.valueOf("image/webp"))
                .cacheControl(CacheControl.noStore())
                .body(resource);
    }
}
