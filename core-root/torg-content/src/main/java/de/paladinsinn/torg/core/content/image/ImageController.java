/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image;

import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.core.application.image.InvalidImageException;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Reads images anonymously and accepts uploads of authenticated users (ADR-042). The application's security
 * configuration decides who may reach {@code POST ${torg.images.upload-path}}; the endpoint answers 401 on its own
 * if it is reached without an authenticated user.
 */
@RestController
public class ImageController {
    /** The versioned media type of the framing (ADR-008). */
    public static final String FRAMING_MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final long CACHE_DAYS = 365;

    private final ImageCommand command;
    private final ImageQuery query;
    private final Set<String> privilegedAuthorities;
    private final ImageCallerResolver callers;

    /**
     * A controller without user profiles: the name of the principal owns an upload.
     *
     * @param command    the write use cases.
     * @param query      the read use cases.
     * @param properties the configuration.
     */
    public ImageController(ImageCommand command, ImageQuery query, TorgImagesProperties properties) {
        this(command, query, properties, ImageCallerResolver.PRINCIPAL_NAME);
    }

    /**
     * @param command    the write use cases.
     * @param query      the read use cases.
     * @param properties the configuration.
     * @param callers    names the caller of an upload.
     */
    // Explicit constructor: the privileged authorities are derived from the properties, which Lombok cannot express.
    public ImageController(ImageCommand command, ImageQuery query, TorgImagesProperties properties,
                           ImageCallerResolver callers) {
        this.command = command;
        this.query = query;
        this.callers = callers;
        this.privilegedAuthorities = properties.getPrivilegedRoles().stream()
                .map(role -> "ROLE_" + role).collect(Collectors.toUnmodifiableSet());
    }

    @GetMapping("/images/{id}")
    public ResponseEntity<byte[]> get(@PathVariable UUID id) {
        return query.findById(id)
                .map(image -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(image.getContentType()))
                        .header("X-Content-Type-Options", "nosniff")
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(CACHE_DAYS)).cachePublic().immutable())
                        .body(image.getData()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * The framing of an image (ADR-042): the mode, the focal point, the frame, and the size, all relative values. An
     * image without framing answers with the centre. The answer may change, so it is not cached.
     *
     * @param id the image.
     * @return the framing; 404 for an unknown image.
     */
    @GetMapping(path = "/images/{id}/framing", produces = {FRAMING_MEDIA_TYPE, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<Map<String, Object>> framing(@PathVariable UUID id) {
        return query.findById(id)
                .map(image -> {
                    var framing = image.getFraming() == null ? ImageFraming.CENTRE : image.getFraming();
                    var body = new LinkedHashMap<String, Object>();
                    body.put("mode", framing.mode().name());
                    body.put("focalX", framing.focalX());
                    body.put("focalY", framing.focalY());
                    if (framing.hasFrame()) {
                        body.put("cropX", framing.cropX());
                        body.put("cropY", framing.cropY());
                        body.put("cropWidth", framing.cropWidth());
                        body.put("cropHeight", framing.cropHeight());
                    }
                    if (image.getWidth() != null && image.getHeight() != null) {
                        body.put("width", image.getWidth());
                        body.put("height", image.getHeight());
                    }
                    return ResponseEntity.ok()
                            .header("X-Content-Type-Options", "nosniff")
                            .cacheControl(CacheControl.noCache())
                            .body((Map<String, Object>) body);
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping(path = "${torg.images.upload-path:/api/images}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> upload(@RequestParam("file") MultipartFile file, Authentication authentication)
            throws IOException {
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken
                || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        var privileged = authentication.getAuthorities().stream()
                .anyMatch(authority -> privilegedAuthorities.contains(authority.getAuthority()));
        var image = command.upload(file.getBytes(), callers.resolve(authentication, privileged));
        var url = ImageUrls.urlOf(image.getId());
        return ResponseEntity
                .created(URI.create(ServletUriComponentsBuilder.fromCurrentContextPath().path(url).toUriString()))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("id", image.getId().toString(), "url", url));
    }

    @ExceptionHandler(InvalidImageException.class)
    public ResponseEntity<ProblemDetail> invalidImage(InvalidImageException exception) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, String.join(" ", exception.violations()));
        problem.setTitle("Invalid image");
        problem.setProperty("violations", exception.violations());
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }
}
