/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.image;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Reads the width and the height of an image from its header (ADR-042): PNG ({@code IHDR}), JPEG (the first start of
 * frame), and WebP ({@code VP8 }, {@code VP8L}, {@code VP8X}). Plain Java SE: the image is never decoded.
 */
public final class ImageDimensions {
    private static final int TAG_LENGTH = 4;
    private static final int PNG_HEADER = 24;
    private static final int PNG_CHUNK_TYPE = 12;
    private static final int PNG_WIDTH = 16;
    private static final int PNG_HEIGHT = 20;
    private static final int JPEG_FIRST_MARKER = 2;
    private static final int JPEG_MARKER_LENGTH = 2;
    private static final int JPEG_SEGMENT_HEADER = 4;
    private static final int JPEG_FRAME_HEADER = 9;
    private static final int JPEG_FRAME_HEIGHT = 5;
    private static final int JPEG_FRAME_WIDTH = 7;
    private static final int RIFF_CHUNK = 12;
    private static final int RIFF_DATA = 20;
    private static final int VP8_START_CODE = 23;
    private static final int VP8_START_BYTE = 0x9D;
    private static final int VP8_WIDTH = 26;
    private static final int VP8_HEIGHT = 28;
    private static final int VP8_SIZE_MASK = 0x3FFF;
    private static final int VP8L_SIGNATURE = 0x2F;
    private static final int VP8L_BITS = 21;
    private static final int VP8L_HEIGHT_SHIFT = 14;
    private static final int VP8X_WIDTH = 24;
    private static final int VP8X_HEIGHT = 27;
    private static final int BYTE = 0xFF;
    private static final int BYTE_BITS = 8;
    private static final int SHORT_BITS = 16;
    private static final int THREE_BYTES_BITS = 24;
    private static final int SHORT_LENGTH = 2;
    private static final int THREE_BYTES_LENGTH = 3;
    private static final int MARKER = 0xFF;
    private static final int SOF0 = 0xC0;
    private static final int SOF15 = 0xCF;
    private static final int DHT = 0xC4;
    private static final int JPG = 0xC8;
    private static final int DAC = 0xCC;
    private static final int TEM = 0x01;
    private static final int RST0 = 0xD0;
    private static final int RST7 = 0xD7;
    private static final int SOI = 0xD8;

    private ImageDimensions() {
    }

    /**
     * The size of an image in pixels.
     *
     * @param width  the width, {@code > 0}.
     * @param height the height, {@code > 0}.
     */
    public record Size(int width, int height) {
    }

    /**
     * @param data the image; may be {@code null}.
     * @return the size; empty for an unknown type, a broken header, or a size of zero.
     */
    public static Optional<Size> of(final byte[] data) {
        String type = new ImagePolicy().detectContentType(data).orElse("");
        Size size = switch (type) {
            case "image/png" -> png(data);
            case "image/jpeg" -> jpeg(data);
            case "image/webp" -> webp(data);
            default -> null;
        };
        return Optional.ofNullable(size).filter(found -> found.width() > 0 && found.height() > 0);
    }

    private static String tag(final byte[] data, final int offset) {
        return new String(data, offset, TAG_LENGTH, StandardCharsets.US_ASCII);
    }

    private static Size png(final byte[] data) {
        if (data.length < PNG_HEADER || !"IHDR".equals(tag(data, PNG_CHUNK_TYPE))) {
            return null;
        }
        return new Size(bigEndian32(data, PNG_WIDTH), bigEndian32(data, PNG_HEIGHT));
    }

    private static Size jpeg(final byte[] data) {
        int offset = JPEG_FIRST_MARKER;
        while (offset + 1 < data.length) {
            if ((data[offset] & BYTE) != MARKER) {
                return null;
            }
            int marker = data[offset + 1] & BYTE;
            if (marker == MARKER) {
                // A fill byte before the marker.
                offset++;
                continue;
            }
            if (marker == TEM || marker == SOI || (marker >= RST0 && marker <= RST7)) {
                offset += JPEG_MARKER_LENGTH;
                continue;
            }
            if (offset + JPEG_SEGMENT_HEADER > data.length) {
                return null;
            }
            int length = bigEndian16(data, offset + JPEG_MARKER_LENGTH);
            if (marker >= SOF0 && marker <= SOF15 && marker != DHT && marker != JPG && marker != DAC) {
                return offset + JPEG_FRAME_HEADER > data.length ? null
                        : new Size(bigEndian16(data, offset + JPEG_FRAME_WIDTH),
                        bigEndian16(data, offset + JPEG_FRAME_HEIGHT));
            }
            if (length < SHORT_LENGTH) {
                return null;
            }
            offset += JPEG_MARKER_LENGTH + length;
        }
        return null;
    }

    private static Size webp(final byte[] data) {
        if (data.length < RIFF_DATA) {
            return null;
        }
        return switch (tag(data, RIFF_CHUNK)) {
            case "VP8 " -> data.length < VP8_HEIGHT + SHORT_LENGTH || (data[VP8_START_CODE] & BYTE) != VP8_START_BYTE
                    ? null
                    : new Size(littleEndian16(data, VP8_WIDTH) & VP8_SIZE_MASK,
                    littleEndian16(data, VP8_HEIGHT) & VP8_SIZE_MASK);
            case "VP8L" -> {
                if (data.length < VP8L_BITS + TAG_LENGTH || (data[RIFF_DATA] & BYTE) != VP8L_SIGNATURE) {
                    yield null;
                }
                int bits = littleEndian32(data, VP8L_BITS);
                yield new Size((bits & VP8_SIZE_MASK) + 1, ((bits >>> VP8L_HEIGHT_SHIFT) & VP8_SIZE_MASK) + 1);
            }
            case "VP8X" -> data.length < VP8X_HEIGHT + THREE_BYTES_LENGTH ? null
                    : new Size(littleEndian24(data, VP8X_WIDTH) + 1, littleEndian24(data, VP8X_HEIGHT) + 1);
            default -> null;
        };
    }

    private static int bigEndian16(final byte[] data, final int offset) {
        return ((data[offset] & BYTE) << BYTE_BITS) | (data[offset + 1] & BYTE);
    }

    private static int bigEndian32(final byte[] data, final int offset) {
        return (bigEndian16(data, offset) << SHORT_BITS) | bigEndian16(data, offset + SHORT_LENGTH);
    }

    private static int littleEndian16(final byte[] data, final int offset) {
        return (data[offset] & BYTE) | ((data[offset + 1] & BYTE) << BYTE_BITS);
    }

    private static int littleEndian24(final byte[] data, final int offset) {
        return littleEndian16(data, offset) | ((data[offset + SHORT_LENGTH] & BYTE) << SHORT_BITS);
    }

    private static int littleEndian32(final byte[] data, final int offset) {
        return littleEndian24(data, offset) | ((data[offset + THREE_BYTES_LENGTH] & BYTE) << THREE_BYTES_BITS);
    }
}
