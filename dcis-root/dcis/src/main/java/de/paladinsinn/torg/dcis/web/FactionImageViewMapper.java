/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.web.model.FactionImagesView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * Builds the view of the faction images (ADR-042, ADR-043): the image section of the detail page.
 */
@Component
@RequiredArgsConstructor
public class FactionImageViewMapper {
    private final MessageLocalizer t;

    /**
     * @param frame   the layout data.
     * @param faction the faction.
     * @param caller  the viewer.
     * @return the images of the faction for its detail page; the source URLs only for {@code ORGA} and
     *         {@code ADMIN}.
     */
    public FactionImagesView images(final Frame frame, final Faction faction, final OperativeCaller caller) {
        List<FactionImagesView.Shown> shown = Arrays.stream(FactionImageKind.values())
                .filter(kind -> faction.image(kind) != null)
                .map(kind -> {
                    FactionImage image = faction.image(kind);
                    // Only ORGA and ADMIN see where an imported image came from.
                    return new FactionImagesView.Shown(legend(kind), src(frame, image),
                            image.alt() == null ? "" : image.alt(), caller.isPrivileged() ? image.sourceUrl() : null,
                            kind == FactionImageKind.SYMBOL ? frame.image(ImageUrls.urlOf(image.imageId())) : null);
                })
                .toList();
        return new FactionImagesView(shown);
    }

    private String legend(final FactionImageKind kind) {
        return t.text("factions.images." + kind.getSlug());
    }

    private static String src(final Frame frame, final FactionImage image) {
        return frame.ctx() + ImageUrls.urlOf(image.imageId());
    }
}
