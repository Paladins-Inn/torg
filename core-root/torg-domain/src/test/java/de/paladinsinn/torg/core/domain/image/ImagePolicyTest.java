/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.image;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ImagePolicyTest {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0};
    private static final byte[] WEBP = {'R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'E', 'B', 'P'};
    private final ImagePolicy policy = new ImagePolicy();

    @Test
    void detectsTheSupportedTypesByMagicBytes() {
        assertThat(policy.detectContentType(PNG)).contains("image/png");
        assertThat(policy.detectContentType(JPEG)).contains("image/jpeg");
        assertThat(policy.detectContentType(WEBP)).contains("image/webp");
    }

    @Test
    void rejectsEverythingElse() {
        assertThat(policy.detectContentType(null)).isEmpty();
        assertThat(policy.detectContentType(new byte[0])).isEmpty();
        assertThat(policy.detectContentType("<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes())).isEmpty();
        assertThat(policy.detectContentType(new byte[] {(byte) 0x89, 'P', 'N'})).isEmpty();
        assertThat(policy.detectContentType(new byte[] {(byte) 0x89, 'P', 'N', 'X', '\r', '\n', 0x1A, '\n'})).isEmpty();
        // RIFF but not WebP, and RIFF too short to carry the WebP tag
        assertThat(policy.detectContentType(new byte[] {'R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'A', 'V', 'E'})).isEmpty();
        assertThat(policy.detectContentType(new byte[] {'R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'E', 'B'})).isEmpty();
    }

    @Test
    void acceptsAValidImage() {
        assertThat(policy.violations(PNG)).isEmpty();
    }

    @Test
    void reportsEmptyImages() {
        assertThat(policy.violations(null)).containsExactly("The image is empty.");
        assertThat(policy.violations(new byte[0])).containsExactly("The image is empty.");
    }

    @Test
    void reportsUnsupportedTypes() {
        assertThat(policy.violations("<svg/>".getBytes())).hasSize(1).first().asString().contains("not supported");
    }

    @Test
    void reportsOversizedImages() {
        var policy = new ImagePolicy(PNG.length - 1);
        assertThat(policy.violations(PNG)).hasSize(1).first().asString().contains("larger than");
        assertThat(policy.violations(new byte[PNG.length])).hasSize(2);
        assertThat(new ImagePolicy(PNG.length).violations(PNG)).isEmpty();
    }

    @Test
    void defaultMaximumIsOneMebibyte() {
        assertThat(ImagePolicy.DEFAULT_MAX_SIZE).isEqualTo(1024 * 1024);
    }
}
