/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * The images of a faction (ADR-042, ADR-043): the kinds, the value of an image, the image fields of the faction, and
 * the rules that do not depend on the shared image function.
 */
class FactionImageTest {
    private static final UUID IMAGE = UUID.fromString("5e000000-0000-4000-8000-0000000000d1");
    private static final Clock CREATED = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);
    private static final Clock CHANGED = Clock.fixed(Instant.parse("2026-12-24T11:00:00Z"), ZoneOffset.UTC);

    private final FactionImagePolicy policy = new FactionImagePolicy();

    @Test
    void theKindsHaveStableSlugs() {
        assertThat(FactionImageKind.LOGO.getSlug()).isEqualTo("logo");
        assertThat(FactionImageKind.ofSlug("favicon")).contains(FactionImageKind.FAVICON);
        assertThat(FactionImageKind.ofSlug("symbol")).contains(FactionImageKind.SYMBOL);
        assertThat(FactionImageKind.ofSlug("banner")).isEmpty();
        assertThat(FactionImageKind.ofSlug(null)).isEmpty();
    }

    @Test
    void anImageNeedsAnIdAndTrimsItsAlternativeText() {
        assertThatNullPointerException().isThrownBy(() -> new FactionImage(null, null, null));
        assertThat(new FactionImage(IMAGE, null, "  SYN logo ").alt()).isEqualTo("SYN logo");
        assertThat(new FactionImage(IMAGE, null, " ").alt()).isNull();
        assertThat(new FactionImage(IMAGE, "https://example.org/a.png", null).withAlt("SYN new"))
                .isEqualTo(new FactionImage(IMAGE, "https://example.org/a.png", "SYN new"));
    }

    @Test
    void aFactionSetsAndRemovesEachImageAndRecordsTheChange() {
        Faction faction = Faction.newFor("invented-order", "SYN order", null, "core-earth", UUID.randomUUID(), null,
                CREATED);
        FactionImage image = new FactionImage(IMAGE, null, "SYN alt");

        assertThat(faction.image(FactionImageKind.LOGO)).isNull();
        for (FactionImageKind kind : FactionImageKind.values()) {
            Faction changed = faction.withImage(kind, image, CHANGED);
            assertThat(changed.image(kind)).isEqualTo(image);
            assertThat(changed.getModified()).isEqualTo(OffsetDateTime.now(CHANGED));
            assertThat(changed.getName()).isEqualTo("SYN order");
            assertThat(changed.withImage(kind, null, CHANGED).image(kind)).isNull();
        }
        Faction all = faction.withImage(FactionImageKind.LOGO, image, CHANGED)
                .withImage(FactionImageKind.FAVICON, image, CHANGED)
                .withImage(FactionImageKind.SYMBOL, image, CHANGED);
        assertThat(all.getLogo()).isEqualTo(image);
        assertThat(all.getFavicon()).isEqualTo(image);
        assertThat(all.getSymbol()).isEqualTo(image);
    }

    @Test
    void anAlternativeTextHasAMaximumLength() {
        assertThat(policy.violationsOfAlt("logoAlt", null)).isEmpty();
        assertThat(policy.violationsOfAlt("logoAlt", "a".repeat(FactionImagePolicy.ALT_MAX_LENGTH) + "  ")).isEmpty();
        assertThat(policy.violationsOfAlt("logoAlt", "a".repeat(FactionImagePolicy.ALT_MAX_LENGTH + 1)))
                .containsExactly(Violation.of("logoAlt", Violation.LENGTH, 0, FactionImagePolicy.ALT_MAX_LENGTH));
    }

    @Test
    void anImportUrlIsAnAbsoluteHttpsUrlWithAHostAndWithoutCredentials() {
        assertThat(policy.violationsOfSourceUrl("logo", "https://images.example.org/logo.png")).isEmpty();
        assertThat(policy.violationsOfSourceUrl("logo", "HTTPS://images.example.org/logo.png")).isEmpty();
        assertThat(policy.violationsOfSourceUrl("logo", null))
                .containsExactly(Violation.of("logo", Violation.REQUIRED));
        assertThat(policy.violationsOfSourceUrl("logo", " "))
                .containsExactly(Violation.of("logo", Violation.REQUIRED));
        assertThat(policy.violationsOfSourceUrl("logo", "https://e.org/" + "a".repeat(2000)))
                .containsExactly(Violation.of("logo", Violation.LENGTH, 0, FactionImagePolicy.SOURCE_URL_MAX_LENGTH));
        // The violation shows the URL without user information, query, and fragment, never a credential.
        java.util.Map<String, String> shown = new java.util.LinkedHashMap<>();
        shown.put("http://example.org/a.png?token=secret", "http://example.org/a.png");
        shown.put("ftp://example.org/a.png", "ftp://example.org/a.png");
        shown.put("/images/a", "");
        shown.put("https:///a.png", "");
        shown.put("https://user:secret@example.org/a.png", "https://example.org/a.png");
        shown.put("https://exa mple.org/", "");
        shown.put("file:/etc/passwd", "");
        shown.forEach((forbidden, displayed) -> assertThat(policy.violationsOfSourceUrl("logo", forbidden))
                .as(forbidden).containsExactly(Violation.of("logo", Violation.IMAGE_IMPORT_FORBIDDEN, displayed)));
    }

    @Test
    void theStoredSourceKeepsSchemeHostPortAndPathOnly() {
        assertThat(FactionImagePolicy.sourceOf("HTTPS://user:pw@images.example.org:8443/a/b%20c.png?sig=x#top"))
                .isEqualTo("https://images.example.org:8443/a/b%20c.png");
        assertThat(FactionImagePolicy.sourceOf(" https://images.example.org ")).isEqualTo("https://images.example.org");
        assertThat(FactionImagePolicy.sourceOf("https://[2001:db8::1]/a.png")).isEqualTo("https://[2001:db8::1]/a.png");
        assertThat(FactionImagePolicy.sourceOf("mailto:someone")).isNull();
        assertThat(FactionImagePolicy.sourceOf("/relative")).isNull();
        assertThat(FactionImagePolicy.sourceOf("https://exa mple.org/")).isNull();
        assertThat(FactionImagePolicy.sourceOf(null)).isNull();
        assertThat(FactionImagePolicy.sourceOf(" ")).isNull();
        assertThat(FactionImagePolicy.displayed("https://e.org/x?token=1")).isEqualTo("https://e.org/x");
        assertThat(FactionImagePolicy.displayed("no url")).isEmpty();
    }

    @Test
    void theFaviconIsASquarePng() {
        assertThat(policy.isSquarePng(png(32, 32))).isTrue();
        assertThat(policy.isSquarePng(png(32, 16))).isFalse();
        assertThat(policy.isSquarePng(png(0, 0))).isFalse();
        assertThat(policy.isSquarePng(png(-1, -1))).isFalse();
        assertThat(policy.isSquarePng(null)).isFalse();
        assertThat(policy.isSquarePng(new byte[10])).isFalse();
        byte[] jpeg = png(32, 32);
        jpeg[0] = (byte) 0xFF;
        assertThat(policy.isSquarePng(jpeg)).isFalse();
        byte[] noHeader = png(32, 32);
        noHeader[12] = 'X';
        assertThat(policy.isSquarePng(noHeader)).isFalse();
    }

    @Test
    void theNewViolationsHaveEnglishMessages() {
        assertThat(Violation.of("logo", Violation.IMAGE_INVALID).message()).contains("PNG, JPEG, or WebP");
        assertThat(Violation.of("favicon", Violation.FAVICON).message()).contains("square PNG");
        assertThat(Violation.of("logo", Violation.IMAGE_IMPORT_FORBIDDEN, "u").message()).contains("public server");
        assertThat(Violation.of("logo", Violation.IMAGE_IMPORT_FAILED, "u").message()).contains("could not be loaded");
        assertThat(Violation.of("logo", Violation.IMAGE_UNKNOWN).message()).contains("does not exist");
    }

    /** The signature and the header chunk of a PNG image of the given size. */
    static byte[] png(final int width, final int height) {
        return ByteBuffer.allocate(33).put(new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'})
                .putInt(13).put(new byte[]{'I', 'H', 'D', 'R'}).putInt(width).putInt(height).array();
    }
}
