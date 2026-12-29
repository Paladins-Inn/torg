/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * The submitted fields of the form of a decision point (ADR-062).
 *
 * @param shownRated       whether the form showed the decision point as rated; {@code null} for a new one.
 * @param shownFactions    the slugs of the factions that the form showed as assigned; a faction that somebody else
 *         removed meanwhile does not come back.
 * @param name             the name.
 * @param shortDescription the short description.
 * @param longText         the world history as Markdown.
 * @param image            the id or address of a stored image; blank for none.
 * @param imageFile        an uploaded image for the shared image function, if any.
 * @param removeImage      whether the image is removed.
 * @param earliestStart    the earliest start as date ({@code yyyy-MM-dd}) in the zone of the user.
 * @param target           the target as date ({@code yyyy-MM-dd}) in the zone of the user.
 * @param factions         the slugs of the factions.
 * @param historyEntry     the text of the history entry.
 * @param ced              the Core Earth Date (CED) as {@code yyyy-MM-dd} (ADR-062).
 */
public record DecisionPointFormInput(Boolean shownRated, List<String> shownFactions, String name, String shortDescription, String longText,
                                     String image, MultipartFile imageFile,
                                     Boolean removeImage, String earliestStart, String target, List<String> factions,
                                     String historyEntry, String ced) {
    /**
     * @return {@code true} if the user removes the image.
     */
    public boolean removesImage() {
        return Boolean.TRUE.equals(removeImage);
    }
}
