/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.api;

import de.paladinsinn.torg.core.application.systeminformation.InvalidSystemInformationException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationAccessDeniedException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationConflictException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationNotFoundException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.content.systeminformation.TorgSystemInformationProperties;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationPolicy;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationViolation;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * The REST API of the system information (ADR-006, ADR-008, ADR-059), only for the admins: the current message, the
 * old messages, one message, creating or replacing the current message, changing a message, and deleting the current
 * message. The base path is {@code torg.system-information.api-path}; the application secures it as well, and the
 * controller answers 401 without a login and 403 without the authority {@code torg.system-information.admin-authority}.
 * Timestamps are UTC (ISO 8601 with the suffix {@code Z}). Thin controller: HTTP mapping only.
 */
@RestController
@RequestMapping(value = "${" + TorgSystemInformationProperties.PREFIX + ".api-path:/api/system-information}",
        produces = {SystemInformationController.MEDIA_TYPE, MediaType.APPLICATION_JSON_VALUE})
public class SystemInformationController {
    /** The versioned media type of the bodies (ADR-008, IANA PEN 33132). */
    public static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    /** The largest page size of the API. */
    public static final int MAX_PAGE_SIZE = 100;
    private static final String BY_ID = "/{id:[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}}";

    private final SystemInformationQuery query;
    private final SystemInformationCommand command;
    private final SystemInformationDtoMapper mapper;
    private final String adminAuthority;
    private final String apiPath;
    private final String defaultLanguage;
    private final Clock clock;
    private final SystemInformationAuthorResolver authors;

    // Explicit constructor: the caller is named by the default author resolver.
    public SystemInformationController(final SystemInformationQuery query, final SystemInformationCommand command,
                                       final SystemInformationDtoMapper mapper,
                                       final TorgSystemInformationProperties properties, final Clock clock) {
        this(query, command, mapper, properties, clock, new DefaultSystemInformationAuthorResolver());
    }

    // Explicit constructor: the authority, the path, and the language are taken from the properties.
    public SystemInformationController(final SystemInformationQuery query, final SystemInformationCommand command,
                                       final SystemInformationDtoMapper mapper,
                                       final TorgSystemInformationProperties properties, final Clock clock,
                                       final SystemInformationAuthorResolver authors) {
        this.query = query;
        this.command = command;
        this.mapper = mapper;
        this.adminAuthority = properties.getAdminAuthority();
        this.apiPath = properties.getApiPath();
        this.defaultLanguage = SystemInformationPolicy.language(properties.getDefaultLanguage());
        this.clock = clock;
        this.authors = authors;
    }

    /** @return the current message, whether its time window has started or not. */
    @GetMapping("/current")
    public ResponseEntity<SystemInformationDetailDto> current(final Authentication authentication) {
        var caller = caller(authentication);
        requireAdmin(caller);
        return query.findCurrent()
                .map(message -> ResponseEntity.ok(mapper.toDetail(message, now())))
                .orElseThrow(NoCurrentMessageException::new);
    }

    /** Creates a new current message; the former current message becomes an old message. */
    @PostMapping(consumes = {MEDIA_TYPE, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<SystemInformationDetailDto> publish(@RequestBody final SystemInformationWriteDto body,
                                                              final Authentication authentication) {
        var caller = caller(authentication);
        var message = command.publish(mapper.toDraft(body), caller);
        var location = ServletUriComponentsBuilder.fromCurrentContextPath().path(apiPath + "/" + message.getId())
                .toUriString();
        return ResponseEntity.created(URI.create(location)).body(mapper.toDetail(message, now()));
    }

    /** Deletes the current message: it becomes an old message. */
    @DeleteMapping("/current")
    public ResponseEntity<Void> withdraw(final Authentication authentication) {
        if (command.withdraw(caller(authentication)).isEmpty()) {
            throw new NoCurrentMessageException();
        }
        return ResponseEntity.noContent().build();
    }

    /** @return one page of at most {@value #MAX_PAGE_SIZE} old messages, the most recently archived first. */
    @GetMapping("/history")
    public SystemInformationPageDto history(@RequestParam(defaultValue = "0") final int page,
                                            @RequestParam(defaultValue = "20") final int size,
                                            final Authentication authentication) {
        return mapper.toPage(query.findHistory(page, Math.min(size, MAX_PAGE_SIZE), caller(authentication)), defaultLanguage);
    }

    /** @return one message, current or old. */
    @GetMapping(BY_ID)
    public SystemInformationDetailDto get(@PathVariable final UUID id, final Authentication authentication) {
        return query.findById(id, caller(authentication))
                .map(message -> mapper.toDetail(message, now()))
                .orElseThrow(() -> new SystemInformationNotFoundException(id));
    }

    /** Changes a message, current or old. */
    @PutMapping(value = BY_ID, consumes = {MEDIA_TYPE, MediaType.APPLICATION_JSON_VALUE})
    public SystemInformationDetailDto edit(@PathVariable final UUID id,
                                           @RequestBody final SystemInformationWriteDto body,
                                           final Authentication authentication) {
        var caller = caller(authentication);
        return mapper.toDetail(command.edit(id, body.version(), mapper.toDraft(body), caller), now());
    }

    @ExceptionHandler(UnauthenticatedException.class)
    ResponseEntity<Void> unauthenticated() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    @ExceptionHandler(SystemInformationAccessDeniedException.class)
    ResponseEntity<Void> forbidden() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    @ExceptionHandler(SystemInformationNotFoundException.class)
    ResponseEntity<ProblemDetail> notFound(final SystemInformationNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "System information not found", exception.getMessage(), List.of());
    }

    @ExceptionHandler(NoCurrentMessageException.class)
    ResponseEntity<ProblemDetail> noCurrentMessage(final NoCurrentMessageException exception) {
        return problem(HttpStatus.NOT_FOUND, "No current system information", exception.getMessage(), List.of());
    }

    @ExceptionHandler(SystemInformationConflictException.class)
    ResponseEntity<ProblemDetail> conflict(final SystemInformationConflictException exception) {
        return problem(HttpStatus.CONFLICT, "System information changed", exception.getMessage(), List.of());
    }

    @ExceptionHandler(InvalidSystemInformationException.class)
    ResponseEntity<ProblemDetail> invalid(final InvalidSystemInformationException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid system information", exception.getMessage(),
                exception.violations());
    }

    @ExceptionHandler(InvalidTimestampException.class)
    ResponseEntity<ProblemDetail> invalidTimestamp(final InvalidTimestampException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid system information", exception.getMessage(),
                List.of(new SystemInformationViolation(exception.field(), SystemInformationViolation.DATE_TIME,
                        exception.getMessage())));
    }

    private static ResponseEntity<ProblemDetail> problem(final HttpStatus status, final String title,
                                                         final String detail,
                                                         final List<SystemInformationViolation> violations) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        if (!violations.isEmpty()) {
            problem.setProperty("violations", violations);
        }
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }

    private SystemInformationCaller caller(final Authentication authentication) {
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken
                || !authentication.isAuthenticated()) {
            throw new UnauthenticatedException();
        }
        var admin = authentication.getAuthorities().stream()
                .anyMatch(authority -> adminAuthority.equals(authority.getAuthority()));
        return new SystemInformationCaller(authors.authorName(authentication), admin);
    }

    private static void requireAdmin(final SystemInformationCaller caller) {
        if (!caller.admin()) {
            throw new SystemInformationAccessDeniedException("Only an admin may read the current system information "
                    + "through the API.");
        }
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }

    /** The request has no authenticated user. */
    static final class UnauthenticatedException extends RuntimeException {
        UnauthenticatedException() {
            super("A login is required.");
        }
    }

    /** There is no current message. */
    static final class NoCurrentMessageException extends RuntimeException {
        NoCurrentMessageException() {
            super("There is no current system information.");
        }
    }
}
