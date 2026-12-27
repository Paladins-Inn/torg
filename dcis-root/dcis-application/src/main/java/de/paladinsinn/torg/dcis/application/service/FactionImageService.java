/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageChange;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.FactionImageStorePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.RemoteImageException;
import de.paladinsinn.torg.dcis.application.port.out.RemoteImagePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.FactionEvent;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.domain.model.FactionImagePolicy;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Use cases for the images of a faction (ADR-042, ADR-043): logo, favicon, and symbol image. Only {@code ORGA} and
 * {@code ADMIN} change them. Each image is a copy in the shared image function:
 *
 * <ul>
 *     <li>An uploaded file and an image downloaded from an https URL pass the same rules: the image policy of the
 *     image function (PNG, JPEG, or WebP by magic bytes, the size limit), and for the favicon a square PNG image.</li>
 *     <li>An URL is downloaded once, here, through the {@link RemoteImagePort}, which guards against server-side
 *     request forgery. The downloads run before the faction is read, so no database connection waits for another
 *     server (lazy connections, ADR-049). The source URL is stored for traceability, without user information,
 *     query, and fragment, and never linked.</li>
 *     <li>An earlier upload is attached only if the caller uploaded it, as for the title images (ADR-042).</li>
 *     <li>A replaced or removed image is deleted when no data object uses it anymore.</li>
 * </ul>
 *
 * <p>All changes of one call write one history entry in the transaction of the change (ADR-053).</p>
 *
 * @author klenkes74
 */
@Slf4j
@RequiredArgsConstructor
public class FactionImageService implements FactionImageCommand {
    /** The suffix of the field of an alternative text, for example {@code logoAlt}. */
    static final String ALT = "Alt";
    private static final String UPLOADED = "/images/";

    @NonNull
    private final FactionPersistencePort persistence;
    @NonNull
    private final FactionImageStorePort store;
    @NonNull
    private final RemoteImagePort remote;
    @NonNull
    private final ImageReferencePort references;
    @NonNull
    private final ImagePolicy imagePolicy;
    @NonNull
    private final FactionImagePolicy policy;
    /** The domain events of the changes; their listeners write the history (ADR-053) and send them (ADR-003). */
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

    @Override
    public Faction changeImages(final UUID id, final List<FactionImageChange> changes, final String historyEntry,
                                final OperativeCaller caller) {
        log.debug("Changing faction images. id={}, changes={}, caller={}", id, changes.size(), caller.logId());
        return change(() -> persistence.findById(id).filter(faction -> !faction.isDeleted())
                .orElseThrow(() -> new FactionNotFoundException(id)), changes, historyEntry, caller);
    }

    @Override
    public Faction changeImagesBySlug(final String slug, final List<FactionImageChange> changes,
                                      final String historyEntry, final OperativeCaller caller) {
        log.debug("Changing faction images. slug={}, changes={}, caller={}", slug, changes.size(), caller.logId());
        return change(() -> persistence.findBySlug(slug).filter(faction -> !faction.isDeleted())
                .orElseThrow(() -> new FactionNotFoundException(slug)), changes, historyEntry, caller);
    }

    private Faction change(final Supplier<Faction> faction, final List<FactionImageChange> changes,
                           final String historyEntry, final OperativeCaller caller) {
        if (!caller.isPrivileged()) {
            log.info("Faction image change denied: the caller is not privileged. caller={}", caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        Map<FactionImageKind, FactionImageChange> byKind = new EnumMap<>(FactionImageKind.class);
        changes.forEach(change -> byKind.put(change.kind(), change));

        List<Violation> violations = new ArrayList<>(HistoryEntry.violationsOf("historyEntry", historyEntry));
        // The downloads first: no database connection waits for another server (ADR-049).
        Map<FactionImageKind, byte[]> data = new EnumMap<>(FactionImageKind.class);
        byKind.values().stream().filter(change -> change.action() == FactionImageChange.Action.IMPORT)
                .forEach(change -> download(change, data, violations));

        Faction stored = faction.get();
        byKind.values().forEach(change -> check(change, data, violations, caller));
        if (!violations.isEmpty()) {
            log.info("Faction images not saved: data is invalid. slug={}, errors={}", stored.getSlug(), violations);
            throw InvalidFactionException.of(violations);
        }

        Faction toSave = stored;
        for (FactionImageChange change : byKind.values()) {
            toSave = toSave.withImage(change.kind(), imageOf(change, stored.image(change.kind()), data, caller),
                    clock);
        }
        Faction result = persistence.save(toSave);
        publish(DcisChange.UPDATED, result, HistoryOwner.of(toSave), HistoryAction.MODIFIED, historyEntry, caller);
        for (FactionImageKind kind : FactionImageKind.values()) {
            dropReplaced(stored.image(kind), result.image(kind), caller);
        }
        log.info("Faction images changed. faction={}, slug={}, images={}, caller={}", result.getId(),
                result.getSlug(), byKind.keySet(), caller.logId());
        return result;
    }

    /** Publishes the domain event of a change; its listener writes the history entry in this transaction. */
    private void publish(
            final DcisChange change, final Faction changed, final HistoryOwner owner, final HistoryAction action,
            final String text, final OperativeCaller caller) {
        events.publish(new FactionEvent(change, changed, EventHistory.of(caller.profileId(), text,
                HistoryEntries.change(owner, action))));
    }

    private void download(final FactionImageChange change, final Map<FactionImageKind, byte[]> data,
                          final List<Violation> violations) {
        String field = change.kind().getSlug();
        List<Violation> urlViolations = policy.violationsOfSourceUrl(field, change.url());
        if (!urlViolations.isEmpty()) {
            violations.addAll(urlViolations);
            return;
        }
        try {
            data.put(change.kind(), remote.fetch(change.url()));
        } catch (RemoteImageException e) {
            // The log and the violation show the URL without user information, query, and fragment.
            String shown = FactionImagePolicy.displayed(change.url());
            log.info("Faction image not imported. kind={}, source={}, reason={}", change.kind(), shown,
                    e.getReason());
            Violation violation = switch (e.getReason()) {
                case FORBIDDEN -> Violation.of(field, Violation.IMAGE_IMPORT_FORBIDDEN, shown);
                case TOO_LARGE -> Violation.of(field, Violation.IMAGE_INVALID);
                case FAILED -> Violation.of(field, Violation.IMAGE_IMPORT_FAILED, shown);
            };
            violations.add(violation);
        }
    }

    private void check(final FactionImageChange change, final Map<FactionImageKind, byte[]> data,
                       final List<Violation> violations, final OperativeCaller caller) {
        String field = change.kind().getSlug();
        if (change.action() != FactionImageChange.Action.REMOVE) {
            violations.addAll(policy.violationsOfAlt(field + ALT, change.alt()));
        }
        byte[] bytes = switch (change.action()) {
            case UPLOAD -> change.data();
            case IMPORT -> data.get(change.kind());
            case ATTACH -> attached(change, violations, caller);
            case KEEP, REMOVE -> null;
        };
        if (bytes == null) {
            return;
        }
        if (!imagePolicy.violations(bytes).isEmpty()) {
            violations.add(Violation.of(field, Violation.IMAGE_INVALID));
        } else if (change.kind() == FactionImageKind.FAVICON && !policy.isSquarePng(bytes)) {
            violations.add(Violation.of(field, Violation.FAVICON));
        }
    }

    private byte[] attached(final FactionImageChange change, final List<Violation> violations,
                            final OperativeCaller caller) {
        String field = change.kind().getSlug();
        if (change.imageId() == null) {
            violations.add(Violation.of(field, Violation.REQUIRED));
            return null;
        }
        var image = store.find(change.imageId());
        if (image.isEmpty()) {
            violations.add(Violation.of(field, Violation.IMAGE_UNKNOWN));
            return null;
        }
        if (!Objects.equals(image.get().owner(), caller.name())) {
            violations.add(Violation.of(field, Violation.IMAGE_FOREIGN));
            return null;
        }
        return image.get().data();
    }

    private FactionImage imageOf(final FactionImageChange change, final FactionImage before,
                                 final Map<FactionImageKind, byte[]> data, final OperativeCaller caller) {
        return switch (change.action()) {
            case KEEP -> before == null ? null : before.withAlt(change.alt());
            case UPLOAD -> new FactionImage(store.store(change.data(), caller.name()), null, change.alt());
            // The source is kept without user information, query, and fragment: they may carry credentials.
            case IMPORT -> new FactionImage(store.store(data.get(change.kind()), caller.name()),
                    FactionImagePolicy.sourceOf(change.url()), change.alt());
            case ATTACH -> new FactionImage(change.imageId(), null, change.alt());
            case REMOVE -> null;
        };
    }

    private void dropReplaced(final FactionImage before, final FactionImage after, final OperativeCaller caller) {
        if (before == null || (after != null && before.imageId().equals(after.imageId()))) {
            return;
        }
        if (references.isReferenced(UPLOADED + before.imageId())) {
            log.info("Replaced faction image kept: another data object uses it. image={}", before.imageId());
            return;
        }
        store.delete(before.imageId(), caller.name());
        log.debug("Replaced faction image deleted. image={}", before.imageId());
    }
}
