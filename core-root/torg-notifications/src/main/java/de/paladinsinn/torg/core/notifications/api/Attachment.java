/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.Arrays;
import java.util.Objects;

/**
 * A file attached to an email.
 *
 * @param filename    the file name without a path
 * @param contentType the media type, such as {@code application/pdf}
 * @param content     the bytes of the file
 */
public record Attachment(String filename, String contentType, byte[] content) {
    public Attachment {
        Texts.requireNoControl(Texts.requireText(filename, "filename"), "filename");
        if (filename.contains("/") || filename.contains("\\")) {
            throw new IllegalArgumentException("filename must not contain a path");
        }
        Texts.requireNoControl(Texts.requireText(contentType, "contentType"), "contentType");
        content = Objects.requireNonNull(content, "content").clone();
    }

    /** @return a copy of the bytes */
    @Override
    public byte[] content() {
        return content.clone();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Attachment that && filename.equals(that.filename)
                && contentType.equals(that.contentType) && Arrays.equals(content, that.content);
    }

    @Override
    public int hashCode() {
        return Objects.hash(filename, contentType, Arrays.hashCode(content));
    }

    @Override
    public String toString() {
        return "Attachment[" + filename + ", " + contentType + ", " + content.length + " bytes]";
    }
}
