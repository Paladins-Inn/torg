/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.content.image.web.FramedImage;

/**
 * A decision point as tile ({@code fragments/decisionPointTile.jte}): the list of the decision points and the home
 * page (ADR-062).
 *
 * @param url              the detail page.
 * @param name             the name.
 * @param shortDescription the short description.
 * @param image            the image as the browser loads it; {@code null} without an image.
 * @param target           the localised target time.
 * @param factions         the localised names of the factions, joined.
 * @param state            the slug of the state: {@code open}, {@code due}, or {@code rated}.
 * @param stateLabel       the localised state.
 * @param deleted          whether the decision point is deleted.
 * @param ced              the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
 */
public record DecisionPointTileView(String url, String name, String shortDescription, FramedImage image, String target,
                                    String factions, String state, String stateLabel, boolean deleted, String ced) {
    /** @return the address of the image as the browser loads it; {@code null} without an image. */
    public String imageSrc() {
        return image == null ? null : image.src();
    }
}
