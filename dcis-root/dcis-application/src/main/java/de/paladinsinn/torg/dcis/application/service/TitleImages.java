/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.domain.model.ImageUrlPolicy;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The rules of the title image of a mission, a report, or a note to operatives, and of the portrait of an operative
 * (ADR-042). Every url is compared in its canonical form ({@link ImageUrlPolicy#canonical}).
 *
 * <ul>
 *     <li>A change attaches an uploaded image ({@code /images/<uuid>}) only if one of the allowed owners uploaded it:
 *     the caller, and for a report also its commander. An external {@code https://} url and an unchanged image need
 *     no check. So no caller attaches, and later deletes, the image of a third user.</li>
 *     <li>When a change replaces or removes an uploaded image, the image is deleted only if no data object uses it
 *     anymore ({@link ImageReferencePort}): the portrait of an operative or the title image of another object is
 *     never deleted through this object. The deletion runs on behalf of the allowed owners; the image function deletes
 *     the image only for the user who uploaded it.</li>
 * </ul>
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Slf4j
@RequiredArgsConstructor
public class TitleImages {
    /** The prefix of an uploaded image of the shared image function. */
    static final String UPLOADED = "/images/";

    /** The port of the stored images. */
    @NonNull
    private final OperativePortraitPort images;
    /** The data objects that use an image: a used image is never deleted (ADR-042). */
    @NonNull
    private final ImageReferencePort references;

    /**
     * @param before the image url before the change; {@code null} for a new object or no image.
     * @param after  the image url after the change; {@code null} if there is none.
     * @param owners the user profiles of which one MUST have uploaded a newly attached image; {@code null} entries are
     *               ignored.
     * @return the violation {@link Violation#IMAGE_FOREIGN} if the change attaches an uploaded image of somebody else;
     *         empty otherwise.
     */
    public List<Violation> violationsOfAttached(final String imageBefore, final String imageAfter,
                                                final UUID... owners) {
        // Every comparison uses the canonical form, so another spelling of the same image is the same image.
        String before = ImageUrlPolicy.canonical(imageBefore);
        String after = ImageUrlPolicy.canonical(imageAfter);
        if (after == null || after.equals(before) || !after.startsWith(UPLOADED)) {
            return List.of();
        }
        boolean own = Arrays.stream(owners).filter(Objects::nonNull)
                .anyMatch(owner -> images.isUploadedBy(after, owner));
        return own ? List.of() : List.of(Violation.of("imageUrl", Violation.IMAGE_FOREIGN));
    }

    /**
     * Deletes the old image if the change replaced or removed it and no data object uses it anymore; an unchanged
     * image stays.
     *
     * @param before     the image url before the change; {@code null} if there was none.
     * @param after      the image url after the change; {@code null} if there is none.
     * @param owners     the user profiles on whose behalf the image is deleted; {@code null} entries are ignored.
     */
    public void dropReplaced(final String imageBefore, final String imageAfter, final UUID... owners) {
        String before = ImageUrlPolicy.canonical(imageBefore);
        String after = ImageUrlPolicy.canonical(imageAfter);
        if (before == null || before.equals(after) || !before.startsWith(UPLOADED)) {
            return;
        }
        if (references.isReferenced(before)) {
            log.info("Replaced image kept: another data object uses it. image={}", before);
            return;
        }
        Arrays.stream(owners).filter(Objects::nonNull).distinct().forEach(owner -> images.delete(before, owner));
    }

    /**
     * Removes a user profile from its remaining images before its purge (ADR-064); the images stay.
     *
     * @param owner the id of the user profile.
     * @return the number of images that lost their owner.
     */
    public int releaseOwner(final UUID owner) {
        return images.releaseOwner(owner);
    }
}
