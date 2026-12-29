/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen;

import org.springframework.jdbc.core.JdbcTemplate;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Synthetic news of the main page of {@code delphi-council} for the web and UI tests (concept {@code testing.adoc}):
 * four released decision points with a title image (the latest one is released last, so it is the lead article, and the
 * others fill the row of three),
 * released articles of each other kind, with several missions, rumours, and reports, more than the main page shows, of
 * which only some have a title image, two
 * published source objects with drafts for the news ticker, an image that no article attaches, and the images of the
 * articles. The text of the lead article holds Markdown with a script, an image of the article, the foreign image, and a link to the DCIS, so the tests see the
 * sanitising. The lead article has an English and a German variant; all others only English.
 *
 * <p>The data is inserted before the first test of a class and removed after its last test, because the PostgreSQL
 * container is shared with the other integration tests, which expect the known data of {@code cen-data-test}. All ids
 * start with {@value #ID_PREFIX}.</p>
 */
public final class CenNewsData {
    /** The prefix of the ids of this data. */
    public static final String ID_PREFIX = "5e000000-";
    /** The faction of the data. */
    public static final String FACTION = "delphi-council";
    /** The image of the articles. */
    public static final UUID IMAGE = id(0x1, 1);
    /** An image that no article attaches. */
    public static final UUID FOREIGN_IMAGE = id(0x1, 2);
    /** The latest decision point: the lead article. */
    public static final UUID LEAD = article(4);
    /** The headline of the lead article in English. */
    public static final String LEAD_TITLE = "SYN-NEWS Lead Headline";
    /** The headline of the lead article in German. */
    public static final String LEAD_TITLE_DE = "SYN-NEWS Leitartikel";
    /** The headline of the oldest decision point of the row. */
    public static final String ROW_TITLE = "SYN-NEWS Decision Point 1";
    /** The name of the published mission in the ticker. */
    public static final String TICKER_MISSION = "SYN-NEWS Ticker Mission";
    /** The name of the note to operatives in the ticker. */
    public static final String TICKER_NOTE = "SYN-NEWS Ticker Rumour";
    /** The headline of the first released mission, which the main page does not show. */
    public static final String SECTION_MISSION = "SYN-NEWS Section Mission";
    /** The number of decision points with a released article. */
    public static final int DECISION_POINTS = 4;
    /** The number of areas of tiles on the main page: rumours, decision points, and missions with reports. */
    public static final int SECTIONS = 3;
    /** The number of tiles of the main page: four rumours, the lead article, three decision points, and eight others. */
    public static final int MAIN_PAGE_TILES = 16;
    /** The number of released missions, of released notes to operatives, and of released reports. */
    public static final int TILES = 6;
    /** The alternative text of the title images of the additional tiles. */
    public static final String TILE_ALT = "SYN-NEWS painted landscape";

    private static final int FIRST_TILE = 10;
    /** The number before the articles of {@link #fill}. */
    private static final int FILLED = 100;
    private static final int DAYS_BETWEEN_TILES = 4;
    /** The Core Earth Dates lie eight years before the real dates, so a page cannot mix them up. */
    private static final int CED_YEARS = 8;
    private static final int SECONDS_PER_ARTICLE = 60;
    private static final int IMAGE_WIDTH = 960;
    private static final int IMAGE_HEIGHT = 640;

    private static final Instant RELEASED = Instant.parse("2026-12-20T10:00:00Z");

    private CenNewsData() {
    }

    /**
     * @param number the number of a released article of this data, 1 to 9.
     * @return the id of the article.
     */
    public static UUID article(final int number) {
        return id(0x2, number);
    }

    /**
     * Inserts the data.
     *
     * @param jdbc the database.
     */
    public static void insert(final JdbcTemplate jdbc) {
        image(jdbc, IMAGE);
        image(jdbc, FOREIGN_IMAGE);
        for (int number = 1; number <= DECISION_POINTS; number++) {
            String happened = "2026-12-1" + number + "T12:00:00Z";
            source(jdbc, "DECISION_POINT", id(0x3, number), "SYN-NEWS Decision Point Source " + number, happened,
                    null, true);
        }
        for (int number = 1; number < DECISION_POINTS; number++) {
            released(jdbc, number, "DECISION_POINT", id(0x3, number), "SYN-NEWS Decision Point " + number,
                    "SYN-NEWS teaser of decision point " + number + ".", "SYN-NEWS text " + number + ".");
        }
        released(jdbc, DECISION_POINTS, "DECISION_POINT", id(0x3, DECISION_POINTS), LEAD_TITLE,
                "SYN-NEWS lead teaser with *emphasis*<script>alert('teaser')</script>.",
                "SYN-NEWS lead text with **bold** words.<script>alert('text')</script>\n\n"
                        + "![SYN-NEWS map](image:" + IMAGE + ")\n\n"
                        + "![SYN-NEWS foreign](image:" + FOREIGN_IMAGE + ")\n\n"
                        + "[SYN-NEWS mission in the DCIS](https://dcis.example.org/missions/" + id(0x3, 5) + ")");
        jdbc.update("INSERT INTO cen_article_variant (article_id, language, title, teaser, text) VALUES (?, ?, ?, ?, ?)",
                LEAD, "de", LEAD_TITLE_DE, "SYN-NEWS Anreißer.", "SYN-NEWS Text.");

        String[] kinds = {"MISSION", "NOTE_TO_OPERATIVES", "REPORT", "BRIEFING", "OPERATIVE"};
        String[] titles = {SECTION_MISSION, "SYN-NEWS Section Rumour", "SYN-NEWS Section Report",
            "SYN-NEWS Section Briefing", "SYN-NEWS Section Operative"};
        for (int index = 0; index < kinds.length; index++) {
            int number = DECISION_POINTS + 1 + index;
            source(jdbc, kinds[index], id(0x3, number), titles[index], "2026-12-0" + (index + 1) + "T12:00:00Z",
                    "MISSION".equals(kinds[index]) ? Boolean.TRUE : null, false);
            released(jdbc, number, kinds[index], id(0x3, number), titles[index],
                    "SYN-NEWS teaser of " + titles[index] + ".", "SYN-NEWS text of " + titles[index] + ".");
        }

        tiles(jdbc, "MISSION", "Mission", FIRST_TILE);
        tiles(jdbc, "NOTE_TO_OPERATIVES", "Rumour", FIRST_TILE + TILES);
        tiles(jdbc, "REPORT", "Report", FIRST_TILE + 2 * TILES);

        source(jdbc, "MISSION", id(0x4, 1), TICKER_MISSION, "2026-12-21T12:00:00Z", Boolean.TRUE, false);
        draft(jdbc, id(0x5, 1), "MISSION", id(0x4, 1));
        source(jdbc, "NOTE_TO_OPERATIVES", id(0x4, 2), TICKER_NOTE, "2026-12-22T12:00:00Z", null, false);
        draft(jdbc, id(0x5, 2), "NOTE_TO_OPERATIVES", id(0x4, 2));
    }

    /**
     * Removes the data.
     *
     * @param jdbc the database.
     */
    public static void remove(final JdbcTemplate jdbc) {
        String like = ID_PREFIX + "%";
        jdbc.update("DELETE FROM cen_article_image WHERE article_id::text LIKE ?", like);
        jdbc.update("DELETE FROM cen_article_variant WHERE article_id::text LIKE ?", like);
        jdbc.update("DELETE FROM cen_article WHERE id::text LIKE ?", like);
        jdbc.update("DELETE FROM cen_source_faction WHERE source_id::text LIKE ?", like);
        jdbc.update("DELETE FROM cen_source WHERE source_id::text LIKE ?", like);
        jdbc.update("DELETE FROM torg_image WHERE id::text LIKE ?", like);
    }

    /**
     * Adds released articles without a title image, so a category has several pages.
     *
     * @param jdbc  the database.
     * @param kind  the kind of the sources, for example {@code OPERATIVE}.
     * @param count the number of articles, below 100; the last one is the latest release.
     */
    public static void fill(final JdbcTemplate jdbc, final String kind, final int count) {
        for (int number = FILLED + 1; number <= FILLED + count; number++) {
            source(jdbc, kind, id(0x3, number), "SYN-NEWS Filler " + number, "2026-11-01T12:00:00Z", null, false);
            released(jdbc, number, kind, id(0x3, number), "SYN-NEWS Filler " + number, "SYN-NEWS filler.",
                    "SYN-NEWS text.");
        }
    }

    /** Further tiles of a section with teasers of different length; every third one has no title image. */
    private static void tiles(final JdbcTemplate jdbc, final String kind, final String name, final int first) {
        for (int index = 1; index < TILES; index++) {
            int number = first + index;
            String title = "SYN-NEWS " + name + " Tile " + index + (index % 2 == 0 ? " With a Longer Headline" : "");
            source(jdbc, kind, id(0x3, number), title,
                    String.format("2026-12-%02dT12:00:00Z", 1 + index * DAYS_BETWEEN_TILES),
                    "MISSION".equals(kind) ? Boolean.TRUE : null, false);
            released(jdbc, number, kind, id(0x3, number), title,
                    "SYN-NEWS teaser of a tile. ".repeat(1 + index % 4).strip(), "SYN-NEWS text.");
            if (index % 3 != 0) {
                UUID image = id(0x1, number);
                image(jdbc, image);
                titleImage(jdbc, article(number), image);
                jdbc.update("UPDATE cen_article_variant SET title_image_alt = ? WHERE article_id = ?", TILE_ALT,
                        article(number));
            }
        }
    }

    /**
     * Gives an article of this data a title image.
     *
     * @param jdbc    the database.
     * @param article the article.
     * @param image   the stored image.
     */
    public static void titleImage(final JdbcTemplate jdbc, final UUID article, final UUID image) {
        jdbc.update("INSERT INTO cen_article_image (article_id, image_id, position) VALUES (?, ?, 0)", article, image);
        jdbc.update("UPDATE cen_article SET title_image_id = ? WHERE id = ?", image, article);
    }

    /** A synthetic landscape; its colours follow from the id, so the images of a page differ. */
    private static byte[] landscape(final UUID id) {
        float hue = (id.getLeastSignificantBits() & 0xff) * 0.13f;
        BufferedImage image = new BufferedImage(IMAGE_WIDTH, IMAGE_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setPaint(new GradientPaint(0, 0, Color.getHSBColor(hue, 0.55f, 0.45f), 0, IMAGE_HEIGHT,
                Color.getHSBColor(hue + 0.12f, 0.45f, 0.95f)));
        graphics.fillRect(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT);
        graphics.setColor(Color.getHSBColor(hue + 0.15f, 0.2f, 1f));
        graphics.fillOval(620, 150, 130, 130);
        graphics.setColor(Color.getHSBColor(hue + 0.02f, 0.5f, 0.4f));
        graphics.fillPolygon(new int[] {0, 260, 520, 760, 960, 960, 0}, new int[] {470, 210, 440, 260, 420, 640, 640}, 7);
        graphics.setColor(Color.getHSBColor(hue, 0.6f, 0.22f));
        graphics.fillPolygon(new int[] {0, 180, 430, 700, 960, 960, 0}, new int[] {540, 480, 560, 450, 530, 640, 640}, 7);
        graphics.dispose();
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static UUID id(final int group, final int number) {
        return UUID.fromString(String.format("%s%04x-4000-8000-%012x", ID_PREFIX, group, number));
    }

    private static void image(final JdbcTemplate jdbc, final UUID id) {
        byte[] png = landscape(id);
        jdbc.update("INSERT INTO torg_image (id, owner_name, content_type, size_bytes, sha256, created, data, width,"
                        + " height) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)", id, "syn-news", "image/png", png.length,
                id.toString().replace("-", "").substring(0, 32) + id.toString().replace("-", "").substring(0, 32),
                Timestamp.from(RELEASED), png, IMAGE_WIDTH, IMAGE_HEIGHT);
    }

    private static void source(final JdbcTemplate jdbc, final String kind, final UUID id, final String name,
                               final String happened, final Boolean published, final boolean rated) {
        jdbc.update("INSERT INTO cen_source (kind, source_id, row_version, version, name, summary, happened, ced,"
                        + " dcis_published, rated, source_created, fingerprint, received)"
                        + " VALUES (?, ?, 0, 1, ?, ?, ?, ?, ?, ?, ?, ?, now())", kind, id, name, "SYN-NEWS summary.",
                Timestamp.from(Instant.parse(happened)), LocalDate.parse(happened.substring(0, 10)).minusYears(CED_YEARS), published,
                rated ? Timestamp.from(Instant.parse(happened)) : null, Timestamp.from(RELEASED), "syn-news-" + id);
        jdbc.update("INSERT INTO cen_source_faction (kind, source_id, faction_slug) VALUES (?, ?, ?)", kind, id,
                FACTION);
    }

    private static void released(final JdbcTemplate jdbc, final int number, final String kind, final UUID source,
                                 final String title, final String teaser, final String text) {
        UUID id = article(number);
        boolean decisionPoint = "DECISION_POINT".equals(kind);
        // the lead article is the latest release
        long order = number == DECISION_POINTS ? FILLED + 100L : number;
        Timestamp released = Timestamp.from(RELEASED.plusSeconds(order * SECONDS_PER_ARTICLE));
        jdbc.update("INSERT INTO cen_article (id, version, faction_slug, source_kind, source_id, state, edited, created,"
                        + " modified, released, title_image_id) VALUES (?, 0, ?, ?, ?, 'RELEASED', true, ?, ?, ?, ?)",
                id, FACTION, kind, source, released, released, released, decisionPoint ? IMAGE : null);
        if (decisionPoint) {
            jdbc.update("INSERT INTO cen_article_image (article_id, image_id, position) VALUES (?, ?, 0)", id, IMAGE);
        }
        jdbc.update("INSERT INTO cen_article_variant (article_id, language, title, teaser, text) VALUES (?, ?, ?, ?, ?)",
                id, "en", title, teaser, text);
    }

    private static void draft(final JdbcTemplate jdbc, final UUID id, final String kind, final UUID source) {
        Timestamp created = Timestamp.from(RELEASED);
        jdbc.update("INSERT INTO cen_article (id, version, faction_slug, source_kind, source_id, state, edited, created,"
                + " modified) VALUES (?, 0, ?, ?, ?, 'DRAFT', false, ?, ?)", id, FACTION, kind, source, created,
                created);
        jdbc.update("INSERT INTO cen_article_variant (article_id, language, title, teaser, text) VALUES (?, ?, ?, ?, ?)",
                id, "en", "SYN-NEWS draft", "SYN-NEWS draft teaser.", "SYN-NEWS draft text.");
    }
}
