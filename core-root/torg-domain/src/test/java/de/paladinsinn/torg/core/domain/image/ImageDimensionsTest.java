/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.image;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/** The size of synthetic image headers (ADR-042); no image is decoded. */
class ImageDimensionsTest {
    private static byte[] bytes(final int... values) {
        byte[] data = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            data[i] = (byte) values[i];
        }
        return data;
    }

    private static byte[] concat(final byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Arrays.stream(parts).forEach(out::writeBytes);
        return out.toByteArray();
    }

    private static byte[] ascii(final String text) {
        return text.getBytes(StandardCharsets.US_ASCII);
    }

    static byte[] png(final int width, final int height, final String chunk) {
        return concat(bytes(0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13), ascii(chunk),
                bytes(width >>> 24, width >>> 16, width >>> 8, width, height >>> 24, height >>> 16, height >>> 8, height));
    }

    private static byte[] riff(final String chunk, final byte[] payload) {
        return concat(ascii("RIFF"), bytes(0, 0, 0, 0), ascii("WEBP"), ascii(chunk), bytes(0, 0, 0, 0), payload);
    }

    @Test
    void readsThePngHeader() {
        assertThat(ImageDimensions.of(png(1600, 900, "IHDR"))).contains(new ImageDimensions.Size(1600, 900));
        assertThat(ImageDimensions.of(png(1600, 900, "IDAT"))).isEmpty();
        assertThat(ImageDimensions.of(Arrays.copyOf(png(1, 1, "IHDR"), 20))).isEmpty();
        assertThat(ImageDimensions.of(png(0, 900, "IHDR"))).isEmpty();
        assertThat(ImageDimensions.of(png(10, 0, "IHDR"))).isEmpty();
    }

    @Test
    void readsTheFirstStartOfFrameOfAJpeg() {
        byte[] jpeg = bytes(0xFF, 0xD8, 0xFF, 0xE0, 0x00, 0x04, 0x00, 0x00,
                // a fill byte, a standalone marker, a restart marker, a Huffman table (not a frame)
                0xFF, 0xFF, 0x01, 0xFF, 0xD0, 0xFF, 0xC4, 0x00, 0x02,
                0xFF, 0xC2, 0x00, 0x11, 0x08, 0x02, 0x58, 0x03, 0x20);
        assertThat(ImageDimensions.of(jpeg)).contains(new ImageDimensions.Size(800, 600));
        // a repeated start of image and a reserved marker below the frames
        assertThat(ImageDimensions.of(bytes(0xFF, 0xD8, 0xFF, 0xD8, 0xFF, 0x02, 0x00, 0x02,
                0xFF, 0xC1, 0x00, 0x11, 0x08, 0x00, 0x01, 0x00, 0x02))).contains(new ImageDimensions.Size(2, 1));
        assertThat(ImageDimensions.of(bytes(0xFF, 0xD8, 0xFF, 0xC8, 0x00, 0x02, 0xFF, 0xCC, 0x00, 0x02,
                0xFF, 0xC0, 0x00, 0x11, 0x08, 0x00, 0x10, 0x00, 0x20))).contains(new ImageDimensions.Size(32, 16));
    }

    @Test
    void aBrokenJpegHasNoSize() {
        assertThat(ImageDimensions.of(bytes(0xFF, 0xD8, 0xFF, 0xE0, 0x00, 0x04, 0x00, 0x00, 0x12, 0x00))).isEmpty();
        assertThat(ImageDimensions.of(bytes(0xFF, 0xD8, 0xFF, 0xE0, 0x00))).isEmpty();
        assertThat(ImageDimensions.of(bytes(0xFF, 0xD8, 0xFF, 0xE0, 0x00, 0x01))).isEmpty();
        assertThat(ImageDimensions.of(bytes(0xFF, 0xD8, 0xFF, 0xC0, 0x00, 0x11, 0x08))).isEmpty();
        assertThat(ImageDimensions.of(bytes(0xFF, 0xD8, 0xFF, 0xD9))).isEmpty();
        assertThat(ImageDimensions.of(bytes(0xFF, 0xD8, 0xFF, 0xE0, 0x00, 0x02))).isEmpty();
    }

    @Test
    void readsTheThreeKindsOfWebp() {
        byte[] lossy = riff("VP8 ", bytes(0, 0, 0, 0x9D, 0x01, 0x2A, 0x80, 0x02, 0xE0, 0x01));
        assertThat(ImageDimensions.of(lossy)).contains(new ImageDimensions.Size(640, 480));
        byte[] noStart = riff("VP8 ", bytes(0, 0, 0, 0x00, 0x01, 0x2A, 0x80, 0x02, 0xE0, 0x01));
        assertThat(ImageDimensions.of(noStart)).isEmpty();
        assertThat(ImageDimensions.of(riff("VP8 ", bytes(0, 0, 0, 0x9D)))).isEmpty();

        // width 100 and height 50: (100 - 1) | (50 - 1) << 14
        int bits = 99 | (49 << 14);
        byte[] lossless = riff("VP8L", bytes(0x2F, bits, bits >>> 8, bits >>> 16, bits >>> 24));
        assertThat(ImageDimensions.of(lossless)).contains(new ImageDimensions.Size(100, 50));
        assertThat(ImageDimensions.of(riff("VP8L", bytes(0x00, 0, 0, 0, 0)))).isEmpty();
        assertThat(ImageDimensions.of(riff("VP8L", bytes(0x2F)))).isEmpty();

        byte[] extended = riff("VP8X", bytes(0, 0, 0, 0, 0xFF, 0x03, 0x00, 0xFF, 0x01, 0x00));
        assertThat(ImageDimensions.of(extended)).contains(new ImageDimensions.Size(1024, 512));
        assertThat(ImageDimensions.of(riff("VP8X", bytes(0, 0, 0, 0, 0xFF)))).isEmpty();
        assertThat(ImageDimensions.of(riff("ALPH", bytes(0, 0, 0, 0, 0, 0, 0, 0, 0, 0)))).isEmpty();
        assertThat(ImageDimensions.of(Arrays.copyOf(lossy, 16))).isEmpty();
    }

    @Test
    void anUnknownTypeHasNoSize() {
        assertThat(ImageDimensions.of(null)).isEmpty();
        assertThat(ImageDimensions.of(ascii("GIF89a"))).isEmpty();
    }
}
