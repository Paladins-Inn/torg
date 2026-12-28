/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.content.image.web.ImageFieldTexts;
import de.paladinsinn.torg.core.content.image.web.ImageFieldView;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.web.model.FactionImageField;
import de.paladinsinn.torg.dcis.web.model.FormErrors;

import java.util.List;
import java.util.function.Function;

/**
 * The views of the shared image field {@code torg/images/imageField.jte} of {@code torg-content} in the forms of the
 * DCIS (ADR-042, ADR-054): the portrait of an operative, the title image of a mission, a report, and a note to
 * operatives, the image of a decision point, and the images of a faction. The input names stay those that
 * {@link ImageFields} and the controllers read. The templates call these factories.
 */
public final class ImageFieldViews {
    /** The classes of the preview of a title image. */
    static final String TITLE_PREVIEW = "dcis-portrait dcis-image-preview";
    /** The presets of the frame of a title image. */
    static final List<String> TITLE_ASPECTS = List.of("16:9", "4:3", "1:1");
    /** The presets of the frame of a portrait. */
    static final List<String> PORTRAIT_ASPECTS = List.of("3:4", "1:1");

    private ImageFieldViews() {
    }

    /**
     * @param t the texts of the user.
     * @return the texts of the shared image field in the language of the user.
     */
    public static Function<String, String> texts(final MessageLocalizer t) {
        return ImageFieldTexts.forLocale(t.locale());
    }

    /**
     * @param t      the texts of the user.
     * @param url    the URL in the URL input; {@code null} for none.
     * @param src    the preview; {@code null} for none.
     * @param name   the name of the operative.
     * @param errors the errors of the form.
     * @return the portrait field of the operative form.
     */
    public static ImageFieldView portrait(final MessageLocalizer t, final String url, final String src,
                                          final String name, final List<String> errors) {
        return portrait(t, url, src, name, errors, FormErrors.none());
    }

    /**
     * @param t      the texts of the user.
     * @param url    the URL in the URL input; {@code null} for none.
     * @param src    the preview; {@code null} for none.
     * @param name   the name of the operative.
     * @param errors the errors of the form.
     * @param fieldErrors the errors at their fields, for the URL input (A11Y-16).
     * @return the portrait field of the operative form.
     */
    public static ImageFieldView portrait(final MessageLocalizer t, final String url, final String src,
                                          final String name, final List<String> errors,
                                          final FormErrors fieldErrors) {
        return ImageFieldView.builder().id("f-portrait").fileName("portraitFile").urlName("portraitUrl")
                .removeName("portraitRemove").url(url).src(src).alt(t.text("portrait.alt", name))
                .uploadLabel(t.text("portrait.upload")).uploadHint(t.text("portrait.upload.hint"))
                .urlLabel(t.text("portrait.url")).removeLabel(t.text("portrait.remove"))
                // The field also shows the relative address /images/<id> of an uploaded portrait.
                .urlType("text").urlDrop(true).icon("bi-person-badge")
                .framingName("portraitFraming").aspectRatios(PORTRAIT_ASPECTS)
                .previewClass("dcis-portrait dcis-portrait-large").error(invalidImage(t, errors)).urlError(fieldErrors.errorText("f-portrait-url"))
                .build();
    }

    /**
     * @param t      the texts of the user.
     * @param url    the URL in the URL input; {@code null} for none.
     * @param src    the preview; {@code null} for none.
     * @param name   the name of the mission, the report, or the note.
     * @param errors the errors of the form.
     * @return the title image field of a mission, a report, or a note to operatives.
     */
    public static ImageFieldView titleImage(final MessageLocalizer t, final String url, final String src,
                                            final String name, final List<String> errors) {
        return titleImage(t, url, src, name, errors, FormErrors.none());
    }

    /**
     * @param t      the texts of the user.
     * @param url    the URL in the URL input; {@code null} for none.
     * @param src    the preview; {@code null} for none.
     * @param name   the name of the mission, the report, or the note.
     * @param errors the errors of the form.
     * @param fieldErrors the errors at their fields, for the URL input (A11Y-16).
     * @return the title image field of a mission, a report, or a note to operatives.
     */
    public static ImageFieldView titleImage(final MessageLocalizer t, final String url, final String src,
                                            final String name, final List<String> errors,
                                            final FormErrors fieldErrors) {
        return ImageFieldView.builder().id("f-image").fileName("imageFile").urlName("imageUrl")
                .removeName("imageRemove").url(url).src(src).alt(t.text("image.alt", name))
                .uploadLabel(t.text("image.upload")).uploadHint(t.text("image.upload.hint"))
                .urlLabel(t.text("image.url")).removeLabel(t.text("image.remove"))
                .urlType("text").urlDrop(true).previewClass(TITLE_PREVIEW).error(invalidImage(t, errors))
                .framingName("imageFraming").aspectRatios(TITLE_ASPECTS).urlError(fieldErrors.errorText("f-image-url"))
                .build();
    }

    /**
     * @param t      the texts of the user.
     * @param image  the stored image: its id or its address {@code /images/<id>}; {@code null} for none.
     * @param src    the preview; {@code null} for none.
     * @param name   the name of the decision point.
     * @param errors the errors of the form.
     * @return the image field of a decision point (ADR-062): an upload or a stored image of the image function, no
     *         external address.
     */
    public static ImageFieldView decisionPoint(final MessageLocalizer t, final String image, final String src,
                                               final String name, final List<String> errors) {
        return decisionPoint(t, image, src, name, errors, FormErrors.none());
    }

    /**
     * @param t      the texts of the user.
     * @param image  the stored image: its id or its address {@code /images/<id>}; {@code null} for none.
     * @param src    the preview; {@code null} for none.
     * @param name   the name of the decision point.
     * @param errors the errors of the form.
     * @param fieldErrors the errors at their fields, for the URL input (A11Y-16).
     * @return the image field of a decision point (ADR-062): an upload or a stored image of the image function, no
     *         external address.
     */
    public static ImageFieldView decisionPoint(final MessageLocalizer t, final String image, final String src,
                                               final String name, final List<String> errors,
                                               final FormErrors fieldErrors) {
        return ImageFieldView.builder().id("f-image").fileName("imageFile").urlName("image")
                .removeName("removeImage").url(image).src(src).alt(t.text("image.alt", name))
                .uploadLabel(t.text("image.upload")).uploadHint(t.text("image.upload.hint"))
                .urlLabel(t.text("decision-point.image.stored")).urlHint(t.text("decision-point.image.stored.hint"))
                .urlType("text").urlPlaceholder("/images/…").removeLabel(t.text("image.remove"))
                .framingName("imageFraming").aspectRatios(TITLE_ASPECTS)
                .previewClass(TITLE_PREVIEW).error(invalidImage(t, errors)).urlError(fieldErrors.errorText("f-image-url"))
                .build();
    }

    /**
     * @param t         the texts of the user.
     * @param field     one image of the image form of a faction.
     * @param urlImport whether the shared image import is enabled; without it the field has no URL input.
     * @return the field of the image: upload, URL of another website that the server downloads once, removal, and
     *         alternative text (ADR-042, ADR-043). Only the symbol image has a framing, because the pages show a logo
     *         and a favicon whole.
     */
    public static ImageFieldView faction(final MessageLocalizer t, final FactionImageField field,
                                         final boolean urlImport) {
        String kind = field.kind();
        boolean symbol = FactionImageKind.SYMBOL.getSlug().equals(kind);
        return ImageFieldView.builder().id("f-" + kind).fileName(kind + "File")
                .urlName(urlImport ? kind + "Url" : null)
                .removeName(kind + "Remove").altName(kind + "Alt").url(field.url()).src(field.src())
                .alt(field.alt() == null ? t.text("factions.images.preview", field.legend()) : field.alt())
                .altValue(field.alt()).uploadLabel(t.text("factions.images.upload")).uploadHint(field.hint())
                .urlLabel(t.text("factions.images.url")).urlHint(t.text("factions.images.url.hint")).urlDrop(true)
                .removeLabel(t.text("factions.images.remove")).altLabel(t.text("factions.images.alt"))
                .altHint(t.text("factions.images.alt.hint")).accept(field.accept())
                .previewClass("dcis-image-preview dcis-faction-image-preview").error(field.error())
                .framingName(symbol ? "symbolFraming" : null).aspectRatios(symbol ? TITLE_ASPECTS : null)
                .altError(field.altError()).build();
    }

    private static String invalidImage(final MessageLocalizer t, final List<String> errors) {
        String invalid = t.text("error.image-invalid");
        return errors != null && errors.contains(invalid) ? invalid : null;
    }
}
