/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.image;

import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.Optional;

/**
 * Rules for uploaded images (ADR-042): only PNG, JPEG and WebP, recognised by their magic bytes (never by the
 * client supplied type), and a maximum size. SVG and everything else is rejected.
 */
@RequiredArgsConstructor
public final class ImagePolicy {
    /** Default maximum image size: 1 MiB. */
    public static final long DEFAULT_MAX_SIZE = 1_048_576L;

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] WEBP = {'W', 'E', 'B', 'P'};
    private static final int WEBP_TAG_OFFSET = 8;
    private static final int WEBP_MIN_LENGTH = 12;

    private final long maxSize;

    // Explicit constructor: overload that delegates with the default maximum size; Lombok generates the full constructor.
    public ImagePolicy() {
        this(DEFAULT_MAX_SIZE);
    }

    /**
     * Detects the content type from the magic bytes.
     *
     * @param data the file content, may be {@code null}
     * @return {@code image/png}, {@code image/jpeg} or {@code image/webp}; empty for anything else
     */
    public Optional<String> detectContentType(byte[] data) {
        if (data == null) {
            return Optional.empty();
        }
        if (startsWith(data, 0, PNG)) {
            return Optional.of("image/png");
        }
        if (startsWith(data, 0, JPEG)) {
            return Optional.of("image/jpeg");
        }
        if (data.length >= WEBP_MIN_LENGTH && startsWith(data, 0, RIFF) && startsWith(data, WEBP_TAG_OFFSET, WEBP)) {
            return Optional.of("image/webp");
        }
        return Optional.empty();
    }

    /**
     * @param data the file content, may be {@code null}
     * @return the human readable violations; empty if the image is acceptable
     */
    public List<String> violations(byte[] data) {
        if (data == null || data.length == 0) {
            return List.of("The image is empty.");
        }
        var violations = new java.util.ArrayList<String>();
        if (data.length > maxSize) {
            violations.add("The image is larger than " + maxSize + " bytes.");
        }
        if (detectContentType(data).isEmpty()) {
            violations.add("The image type is not supported; only PNG, JPEG and WebP are accepted.");
        }
        return List.copyOf(violations);
    }

    private static boolean startsWith(byte[] data, int offset, byte[] prefix) {
        if (data.length < offset + prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[offset + i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
