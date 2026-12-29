/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.systeminformation;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationPolicy;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationStatus;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationViolation;
import lombok.RequiredArgsConstructor;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Use cases of the system information (ADR-059): at most one current message, old messages that stay stored, and no
 * history entries per message. Only admins change messages or read old ones; everybody may read the shown message.
 */
@RequiredArgsConstructor
public class SystemInformationService implements SystemInformationQuery, SystemInformationCommand {
    /** The largest page of the history, as the web pages select it (ADR-054); the REST API has a smaller limit. */
    public static final int MAX_PAGE_SIZE = PageSize.MAX_LIMIT;

    private final SystemInformationPersistencePort persistence;
    private final SystemInformationPolicy policy;
    private final SystemInformationChangeListener listener;
    private final Clock clock;
    private final Supplier<UUID> ids;

    @Override
    public Optional<SystemInformation> findCurrent() {
        return persistence.findCurrent();
    }

    @Override
    public Optional<SystemInformation> findShown() {
        var now = now();
        return persistence.findCurrent().filter(message -> message.isShownAt(now));
    }

    @Override
    public Optional<SystemInformation> findById(final UUID id, final SystemInformationCaller caller) {
        requireAdmin(caller);
        return persistence.findById(id);
    }

    @Override
    public SystemInformationPage findHistory(final int page, final int size, final SystemInformationCaller caller) {
        requireAdmin(caller);
        return persistence.findArchived(Math.max(0, page), Math.clamp(size, 1, MAX_PAGE_SIZE));
    }

    @Override
    public SystemInformation publish(final SystemInformationDraft draft, final SystemInformationCaller caller) {
        requireAdmin(caller);
        var texts = validTexts(draft);
        var now = now();
        archiveCurrent(now, null);
        var saved = persistence.save(SystemInformation.builder()
                .id(ids.get())
                .texts(texts)
                .start(draft.start())
                .end(draft.end())
                .status(SystemInformationStatus.CURRENT)
                .created(now)
                .modified(now)
                .author(caller.name())
                .build());
        listener.changed();
        return saved;
    }

    @Override
    public SystemInformation edit(final UUID id, final Long version, final SystemInformationDraft draft,
                                  final SystemInformationCaller caller) {
        requireAdmin(caller);
        if (version == null) {
            throw new InvalidSystemInformationException(List.of(new SystemInformationViolation("version",
                    SystemInformationViolation.REQUIRED, "The version of the changed message is required.")));
        }
        var existing = persistence.findById(id).orElseThrow(() -> new SystemInformationNotFoundException(id));
        if (!Objects.equals(existing.getVersion(), version)) {
            throw new SystemInformationConflictException("The system information " + id
                    + " was changed in the meantime.");
        }
        var texts = validTexts(draft);
        var now = now();
        var changed = existing.toBuilder().texts(texts).start(draft.start()).end(draft.end()).modified(now)
                .author(caller.name());
        if (reactivates(existing, draft, now)) {
            archiveCurrent(now, null);
            changed.status(SystemInformationStatus.CURRENT).archived(null);
        }
        var saved = persistence.save(changed.build());
        listener.changed();
        return saved;
    }

    @Override
    public Optional<SystemInformation> withdraw(final SystemInformationCaller caller) {
        requireAdmin(caller);
        var archived = archiveCurrent(now(), caller.name());
        archived.ifPresent(message -> listener.changed());
        return archived;
    }

    /**
     * An old message becomes current again only if the change moves its time window and the new window has not ended.
     */
    private static boolean reactivates(final SystemInformation existing, final SystemInformationDraft draft,
                                       final OffsetDateTime now) {
        return !existing.isCurrent()
                && !existing.hasWindow(draft.start(), draft.end())
                && (draft.end() == null || !SystemInformation.utc(draft.end()).isBefore(now));
    }

    /**
     * Archives the current message. A deletion records the deleting admin as last editor; a replacement keeps the
     * author of the replaced message, because its content does not change.
     */
    private Optional<SystemInformation> archiveCurrent(final OffsetDateTime now, final String editor) {
        return persistence.findCurrent().map(current -> persistence.save(current.toBuilder()
                .status(SystemInformationStatus.ARCHIVED)
                .archived(now)
                .modified(now)
                .author(editor == null ? current.getAuthor() : editor)
                .build()));
    }

    private Map<String, String> validTexts(final SystemInformationDraft draft) {
        var texts = policy.normalise(draft.texts());
        var violations = policy.violations(texts, draft.start(), draft.end());
        if (!violations.isEmpty()) {
            throw new InvalidSystemInformationException(violations);
        }
        return texts;
    }

    private static void requireAdmin(final SystemInformationCaller caller) {
        if (caller == null || !caller.admin()) {
            throw new SystemInformationAccessDeniedException("Only an admin may maintain the system information.");
        }
    }

    private OffsetDateTime now() {
        return SystemInformation.utc(OffsetDateTime.now(clock));
    }
}
