/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.core.application.image.RemoteImageImport;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.dcis.web.model.FactionImageField;
import de.paladinsinn.torg.dcis.web.model.FactionImagesFormView;
import de.paladinsinn.torg.dcis.web.model.FactionImagesView;
import de.paladinsinn.torg.dcis.web.model.FormErrors;
import de.paladinsinn.torg.dcis.web.model.Frame;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Builds the views of the faction images (ADR-042, ADR-043): the image section of the detail page and the image form.
 */
@Component
@RequiredArgsConstructor
public class FactionImageViewMapper {
    /** The end of the field of an alternative text, for example {@code logoAlt}. */
    private static final String ALT = "Alt";
    /** The media types of the file input of the logo and the symbol image, those of the image function. */
    static final String ACCEPT_IMAGES = "image/png,image/jpeg,image/webp";
    /** The media type of the file input of the favicon. */
    static final String ACCEPT_FAVICON = "image/png";

    private final MessageLocalizer t;
    private final HistoryQuery history;
    /** The shared image import; empty if {@code torg.images.remote-import.enabled} is false. */
    private final Optional<RemoteImageImport> remoteImport;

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
        return new FactionImagesView(shown, caller.isPrivileged(), frame.factionPageUrl(faction.getSlug())
                + "/images");
    }

    /**
     * @param frame     the layout data.
     * @param faction   the faction.
     * @param submitted the submitted URLs and alternative texts by input name ({@code logoUrl}, {@code logoAlt}, ...);
     *                  empty to show the stored values.
     * @param historyEntry the submitted text of the history entry; {@code null} for the default text.
     * @param invalid   the rejected change; {@code null} for none.
     * @param name      the display name of the faction.
     * @return the image form.
     */
    public FactionImagesFormView form(final Frame frame, final Faction faction, final Map<String, String> submitted,
                                      final String historyEntry, final InvalidFactionException invalid,
                                      final String name) {
        List<Violation> violations = invalid == null ? List.of() : invalid.violationCodes();
        List<FactionImageField> fields = Arrays.stream(FactionImageKind.values())
                .map(kind -> field(frame, faction, kind, submitted, violations))
                .toList();
        String base = frame.factionPageUrl(faction.getSlug());
        return new FactionImagesFormView(frame, name, base + "/images", base, fields,
                historyEntry != null ? historyEntry
                        : history.defaultText(HistoryOwnerType.FACTION, HistoryAction.MODIFIED),
                violations.stream().map(violation -> ViolationMessages.message(violation, t)).toList(),
                remoteImport.isPresent());
    }

    /**
     * @param invalid the rejected change.
     * @return the errors at the fields of the image form (A11Y-16).
     */
    public FormErrors fieldErrors(final InvalidFactionException invalid) {
        FormErrors errors = new FormErrors(new ArrayList<>(), FactionImageViewMapper::fieldId);
        errors.addAll(invalid.violationCodes(), t);
        return errors;
    }

    /** The input of a field: the alternative text or the upload of an image. */
    private static String fieldId(final String field) {
        return "f-" + (field.endsWith(ALT) ? field.substring(0, field.length() - ALT.length()) + "-alt" : field + "-file");
    }

    private FactionImageField field(final Frame frame, final Faction faction, final FactionImageKind kind,
                                    final Map<String, String> submitted, final List<Violation> violations) {
        String slug = kind.getSlug();
        FactionImage image = faction.image(kind);
        String url = submitted.isEmpty() ? (image == null ? null : image.sourceUrl()) : submitted.get(slug + "Url");
        String alt = submitted.isEmpty() ? (image == null ? null : image.alt()) : submitted.get(slug + "Alt");
        return new FactionImageField(slug, legend(kind), t.text("factions.images." + slug + ".hint"), url,
                image == null ? null : src(frame, image), alt,
                kind == FactionImageKind.FAVICON ? ACCEPT_FAVICON : ACCEPT_IMAGES,
                message(violations, slug), message(violations, slug + "Alt"));
    }

    private String message(final List<Violation> violations, final String field) {
        return violations.stream().filter(violation -> Objects.equals(field, violation.field())).findFirst()
                .map(violation -> ViolationMessages.message(violation, t)).orElse(null);
    }

    private String legend(final FactionImageKind kind) {
        return t.text("factions.images." + kind.getSlug());
    }

    private static String src(final Frame frame, final FactionImage image) {
        return frame.ctx() + ImageUrls.urlOf(image.imageId());
    }
}
