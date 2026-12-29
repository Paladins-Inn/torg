/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen;

import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleFilter;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Synthetic articles for the tests of the editor area (concept {@code testing.adoc}), generated in the test. The ids of
 * the sources and articles start with {@value #ID_PREFIX}; {@link #remove} deletes them and every image of an editor.
 */
public final class EditorNewsData {
    /** The prefix of the ids of this data. */
    public static final String ID_PREFIX = "5e0e0000-";
    /** The faction of the articles. */
    public static final String FACTION = "synthetic-faction";
    /** The user name of the editor of the web tests and the owner of the images. */
    public static final String EDITOR = "syn-editor";
    /** The user profile of the editor of the page tests, which owns the images (ADR-042). */
    public static final UUID EDITOR_PROFILE = UUID.fromString("5e0e0000-0002-4000-8000-000000000001");

    private static final AtomicInteger COUNTER = new AtomicInteger();

    private final SourcePersistencePort sources;
    private final ArticlePersistencePort articles;

    /**
     * @param sources  the source copies.
     * @param articles the articles.
     */
    public EditorNewsData(final SourcePersistencePort sources, final ArticlePersistencePort articles) {
        this.sources = sources;
        this.articles = articles;
    }

    private static UUID id() {
        return UUID.fromString(String.format("%s0001-4000-8000-%012x", ID_PREFIX, COUNTER.incrementAndGet()));
    }

    /**
     * Stores a source object.
     *
     * @param kind the kind.
     * @param name the name.
     * @return the source object.
     */
    public SourceObject source(final SourceKind kind, final String name) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        SourceObject source = SourceObject.builder().ref(new SourceRef(kind, id())).version(1).name(name)
                .summary("SYN-ED summary of " + name).factions(Set.of(FACTION))
                .happened(Instant.parse("2026-12-24T12:00:00Z")).ced(LocalDate.of(2018, 3, 24)).created(now).build();
        sources.save(new SourceRecord(source, now));
        return source;
    }

    /**
     * Stores a draft of {@value #FACTION} in English.
     *
     * @param kind the kind of the source object.
     * @param name the name of the source object and the title of the draft.
     * @return the draft.
     */
    public Article draft(final SourceKind kind, final String name) {
        return articles.save(Article.draft(id(), FACTION, source(kind, name).ref(),
                new ArticleVariant("en", name, "SYN-ED teaser.", "SYN-ED text."),
                Instant.now().truncatedTo(ChronoUnit.SECONDS)));
    }

    /**
     * Stores drafts until {@value #FACTION} has the given number of drafts of the kind, whatever other tests left.
     *
     * @param kind  the kind of the source objects.
     * @param total the number of drafts.
     */
    public void fillDrafts(final SourceKind kind, final long total) {
        long existing = articles.countByState(new ArticleFilter(FACTION, Set.of(ArticleState.DRAFT), kind, false))
                .getOrDefault(ArticleState.DRAFT, 0L);
        for (long number = existing; number < total; number++) {
            draft(kind, "SYN-ED Paged");
        }
    }

    /**
     * Removes the data.
     *
     * @param jdbc the database.
     */
    public static void remove(final JdbcTemplate jdbc) {
        String like = ID_PREFIX + "%";
        jdbc.update("DELETE FROM cen_article WHERE id::text LIKE ?", like);
        jdbc.update("DELETE FROM cen_source WHERE source_id::text LIKE ?", like);
        jdbc.update("DELETE FROM torg_image WHERE owner_name = ? OR owner_name IN"
                + " (SELECT id::text FROM torg_user_profile WHERE user_name = ?)", EDITOR_PROFILE.toString(), EDITOR);
        jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", EDITOR_PROFILE);
    }

    /**
     * Stores the active user profile {@link #EDITOR_PROFILE}, because the check of the session state reads it.
     *
     * @param jdbc the database.
     */
    public static void profile(final JdbcTemplate jdbc) {
        jdbc.update("INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject, user_name)"
                + " VALUES (?, 0, now(), now(), 'https://sso.example.invalid/realms/syn', 'sub-syn-editor-pages',"
                + " 'syn-editor-pages') ON CONFLICT DO NOTHING", EDITOR_PROFILE);
    }

    /**
     * @param width  the width in pixels.
     * @param height the height in pixels.
     * @return a synthetic PNG image: the left half red, the right half blue.
     */
    public static byte[] png(final int width, final int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                image.setRGB(x, y, (x < width / 2 ? Color.RED : Color.BLUE).getRGB());
            }
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
