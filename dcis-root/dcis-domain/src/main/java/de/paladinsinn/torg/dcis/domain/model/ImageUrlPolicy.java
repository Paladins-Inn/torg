/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;


import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * DCIS rule for the url of an image: the portrait of an operative and the title image of a mission, a report, or a
 * note to operatives. The url is either an uploaded image of the shared image function ({@code /images/<uuid>},
 * ADR-042) or an external {@code https://} url without spaces, and it has at most {@value #MAX_LENGTH} characters.
 * {@code null} means that there is no image.
 *
 * @author klenkes74
 * @since 2.0.1
 */
public final class ImageUrlPolicy {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private ImageUrlPolicy() {
    }

    /** Maximum length of an image url. */
    public static final int MAX_LENGTH = 500;

    private static final Pattern UPLOADED_IMAGE = Pattern.compile(
            "^/images/[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");
    private static final String HTTPS = "https://";
    private static final String UPLOADED_PREFIX = "/images/";

    /**
     * The one spelling of an uploaded image: {@code /images/} and the UUID in lower case. Every uploaded image url is
     * stored and compared in this form, so that two spellings of the same image never count as two images (ADR-042).
     * Only the hex digits of the UUID may differ in case; any other variant, such as a trailing slash, a query, or a
     * {@code //} prefix, is no uploaded image and is rejected by {@link #violationsOf}.
     *
     * @param url an image url; may be {@code null}.
     * @return the canonical form of an uploaded image; any other value unchanged.
     */
    public static String canonical(final String url) {
        if (url == null || !UPLOADED_IMAGE.matcher(url).matches()) {
            return url;
        }
        return UPLOADED_PREFIX + url.substring(UPLOADED_PREFIX.length()).toLowerCase(Locale.ROOT);
    }

    /**
     * @param field the name of the field, for example {@code imageUrl}.
     * @param url   the url to check; {@code null} for no image.
     * @param code  the violation code of a url of the wrong form, for example {@link Violation#IMAGE_URL}.
     * @return the violations found; empty if the url is valid or {@code null}.
     */
    public static List<Violation> violationsOf(final String field, final String url, final String code) {
        List<Violation> result = new ArrayList<>();
        if (url == null) {
            return result;
        }
        if (url.length() > MAX_LENGTH) {
            result.add(Violation.of(field, Violation.LENGTH, 0, MAX_LENGTH));
        }
        boolean external = url.startsWith(HTTPS) && url.length() > HTTPS.length() && url.indexOf(' ') < 0;
        if (!external && !UPLOADED_IMAGE.matcher(url).matches()) {
            result.add(Violation.of(field, code));
        }
        return result;
    }
}
