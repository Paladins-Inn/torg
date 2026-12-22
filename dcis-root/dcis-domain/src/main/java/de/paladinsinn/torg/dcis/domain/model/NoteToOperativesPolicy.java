/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.time.Period;
import java.util.ArrayList;
import java.util.List;

/**
 * DCIS rule for the data of a note to operatives.
 *
 * <p>The name has 1 to {@value #NAME_MAX_LENGTH} characters, the description is mandatory and has at most
 * {@value #TEXT_MAX_LENGTH} characters, and the optional internal note has at most {@value #TEXT_MAX_LENGTH}
 * characters. Publish date and start are mandatory, the period is a positive ISO 8601 period (code
 * {@link Violation#PERIOD}), every faction is a faction slug ({@link FactionSlug}), and the optional title image follows
 * {@link ImageUrlPolicy} (code {@link Violation#IMAGE_URL}). Whether the factions exist is checked by the use case.
 * Validated in the use case per constitution §I.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public final class NoteToOperativesPolicy {
    /** Maximum length of the name. */
    public static final int NAME_MAX_LENGTH = 100;
    /** Maximum length of the description and of the internal note. */
    public static final int TEXT_MAX_LENGTH = 5000;

    /**
     * @param note the note to check.
     * @return the violations found as translatable codes; empty if the note is valid.
     */
    public List<Violation> violationsOf(final NoteToOperatives note) {
        List<Violation> result = new ArrayList<>();
        String name = note.getName();
        if (name == null || name.isBlank()) {
            result.add(Violation.of("name", Violation.REQUIRED));
        } else if (name.length() > NAME_MAX_LENGTH) {
            result.add(Violation.of("name", Violation.LENGTH, 1, NAME_MAX_LENGTH));
        }
        String description = note.getDescription();
        if (description == null || description.isBlank()) {
            result.add(Violation.of("description", Violation.REQUIRED));
        } else if (description.length() > TEXT_MAX_LENGTH) {
            result.add(Violation.of("description", Violation.LENGTH, 1, TEXT_MAX_LENGTH));
        }
        if (note.getInternalNote() != null && note.getInternalNote().length() > TEXT_MAX_LENGTH) {
            result.add(Violation.of("internalNote", Violation.LENGTH, 0, TEXT_MAX_LENGTH));
        }
        if (note.getPublishDate() == null) {
            result.add(Violation.of("publishDate", Violation.REQUIRED));
        }
        if (note.getStart() == null) {
            result.add(Violation.of("start", Violation.REQUIRED));
        }
        Period period = note.getPeriod();
        if (period == null) {
            result.add(Violation.of("period", Violation.REQUIRED));
        } else if (period.isZero() || period.isNegative()) {
            result.add(Violation.of("period", Violation.PERIOD));
        }
        note.getFactions().stream()
                .filter(faction -> !FactionSlug.isValid(faction))
                .forEach(faction -> result.add(Violation.of("factions", Violation.PATTERN, FactionSlug.PATTERN)));
        result.addAll(ImageUrlPolicy.violationsOf("imageUrl", note.getImageUrl(), Violation.IMAGE_URL));
        return List.copyOf(result);
    }
}
