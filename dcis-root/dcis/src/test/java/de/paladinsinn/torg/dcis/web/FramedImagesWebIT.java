/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import java.util.Set;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageChange;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.core.content.image.web.ImageRendition;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImageFramingMode;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.DecisionPointTestData;
import de.paladinsinn.torg.dcis.TestImages;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.ui.DcisUiData;
import de.paladinsinn.torg.dcis.web.model.ImageUse;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.DecisionPointTestData.SEED_FROM;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.SEED_TO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The framing of the uploaded images on every kind of page of the DCIS (ADR-042): the portraits of the operatives, the
 * title images of missions, reports, notes to operatives, and decision points, and the symbol image of a faction show
 * the region of their focal point or frame, with an unchanged alternative text. A logo and an external image stay as
 * they are. A list needs one query for the framings of all its images. The forms of a decision point and of a faction
 * store the framing. All data is synthetic and removed after each test.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class FramedImagesWebIT {
    private static final int WIDTH = 400;
    private static final int HEIGHT = 300;
    private static final ImageFraming LEFT = ImageFraming.of(ImageFramingMode.FOCAL_POINT, 0, 0.5, null, null, null,
            null);
    private static final ImageFraming FRAME = ImageFraming.of(ImageFramingMode.FRAME, 0.5, 0.5, 0.25, 0.25, 0.5, 0.5);
    private static final String EXTERNAL = "https://example.org/syn-portrait.png";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private UserProfileLogin profileLogin;
    @Autowired
    private ImageCommand images;
    @Autowired
    private ImageQuery imageQuery;
    @Autowired
    private FactionImageCommand factionImages;
    @Autowired
    private EntityManagerFactory entityManagers;

    private final List<UUID> uploads = new ArrayList<>();
    private MockMvc mvc;
    private DecisionPointTestData points;
    private RequestPostProcessor orga;
    private ImageCaller own;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        TestUserProfiles.TestUser user = new TestUserProfiles.Users(profileLogin).get("framed-images-orga");
        orga = user.login("ORGA");
        own = new ImageCaller(user.profileId().toString(), true);
        DcisUiData.remove(jdbc);
        DcisUiData.insert(jdbc, TestUserProfiles.ISSUER);
        points = new DecisionPointTestData(jdbc);
    }

    @AfterEach
    void cleanUp() {
        points.cleanUp();
        DcisUiData.remove(jdbc);
        uploads.forEach(id -> jdbc.update("delete from torg_image where id = ?", id));
    }

    private UUID upload(final ImageFraming framing) {
        return upload(framing, new ImageCaller(null, true));
    }

    private UUID upload(final ImageFraming framing, final ImageCaller caller) {
        UUID id = images.upload(TestImages.png(WIDTH, HEIGHT), caller).getId();
        images.frame(id, framing, caller);
        uploads.add(id);
        return id;
    }

    private UUID attach(final String table, final String column, final UUID object, final ImageFraming framing) {
        UUID image = upload(framing);
        jdbc.update("update " + table + " set " + column + " = ? where id = ?", "/images/" + image, object);
        return image;
    }

    private MockHttpServletRequestBuilder inFaction(final String path) {
        return get(path).sessionAttr(FactionSelection.ATTRIBUTE, DcisUiData.FACTION_SLUG);
    }

    private String page(final String path) throws Exception {
        return mvc.perform(inFaction(path).with(orga)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
    }

    private static String framed(final UUID image, final String alt, final ImageFraming framing, final ImageUse use) {
        return "<img src=\"/images/" + image + "\" alt=\"" + alt + "\" style=\""
                + ImageRendition.of(framing, WIDTH, HEIGHT, use.aspect()).imageStyle() + "\"";
    }

    @Test
    void thePortraitOfAnOperativeShowsItsRegionOnEveryPage() throws Exception {
        UUID portrait = attach("dcis_operative", "portrait_url", DcisUiData.OPERATIVE_A1, LEFT);
        jdbc.update("update dcis_operative set portrait_url = ? where id = ?", EXTERNAL, DcisUiData.OPERATIVE_A2);
        String alt = "Portrait of " + DcisUiData.OPERATIVE_A1_NAME;
        String tile = framed(portrait, alt, LEFT, ImageUse.PORTRAIT_TILE);

        assertThat(page("/operative")).contains(tile, "class=\"torg-framed-image dcis-portrait dcis-portrait-thumb\"")
                .containsPattern("<img src=\"" + EXTERNAL + "\" alt=\"Portrait of [^\"]+\" referrerpolicy=");
        assertThat(page("/operative/" + DcisUiData.OPERATIVE_A1))
                .contains(framed(portrait, alt, LEFT, ImageUse.PORTRAIT))
                .contains("class=\"torg-framed-image dcis-portrait dcis-portrait-large\"");
        assertThat(page("/operative/" + DcisUiData.OPERATIVE_A2)).contains("<img src=\"" + EXTERNAL + "\"")
                .doesNotContain("torg-framed-image");
        for (String path : List.of("/missions/" + DcisUiData.MISSION, "/briefings/" + DcisUiData.BRIEFING,
                "/reports/" + DcisUiData.REPORT)) {
            assertThat(page(path)).as(path).contains(tile);
        }
        String tab = mvc.perform(inFaction("/user-profile/" + DcisUiData.PROFILE_HANDLER_A + "/operatives").with(orga)
                .header("HX-Request", "true")).andReturn().getResponse().getContentAsString();
        assertThat(tab).as("the Operatives tab of a user profile").contains(tile);
    }

    @Test
    void theTitleImageOfAnObjectShowsItsRegionOnTheTilesAndTheDetailPage() throws Exception {
        UUID mission = attach("dcis_mission", "image_url", DcisUiData.MISSION, FRAME);
        UUID report = attach("dcis_report", "image_url", DcisUiData.REPORT, LEFT);
        UUID note = attach("dcis_note_to_operatives", "image_url", DcisUiData.note(1), FRAME);
        jdbc.update("update dcis_report set note_id = ? where id = ?", DcisUiData.note(1), DcisUiData.REPORT);

        assertThat(page("/missions")).contains(framed(mission, "", FRAME, ImageUse.TILE));
        assertThat(page("/missions/" + DcisUiData.MISSION)).contains(framed(mission, "", FRAME, ImageUse.TITLE),
                "class=\"torg-framed-image dcis-title-image mb-4\"");
        assertThat(page("/briefings/new?mission=" + DcisUiData.MISSION)).as("the tile beside the briefing form")
                .contains(framed(mission, "", FRAME, ImageUse.TILE));
        assertThat(page("/reports")).contains(framed(report, "", LEFT, ImageUse.TILE));
        assertThat(page("/reports/" + DcisUiData.REPORT)).contains(framed(report, "", LEFT, ImageUse.TITLE),
                framed(note, "", FRAME, ImageUse.TILE));
        assertThat(page("/notes-to-operatives/" + DcisUiData.note(1)))
                .contains(framed(note, "", FRAME, ImageUse.TITLE));
        assertThat(page("/notes-to-operatives?q=" + "SYN-UI-N01")).contains(framed(note, "", FRAME, ImageUse.TILE));
    }

    @Test
    void theHomePageAndThePagesOfTheDecisionPointsShowTheRegions() throws Exception {
        UUID note = attach("dcis_note_to_operatives", "image_url", DcisUiData.note(1), LEFT);
        UUID point = points.insert("SYN framed point", SEED_FROM, SEED_TO, true, DcisUiData.FACTION_SLUG);
        UUID image = upload(FRAME);
        jdbc.update("update dcis_decision_point set image_id = ? where id = ?", image, point);

        String home = mvc.perform(inFaction("/")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        assertThat(home).contains(framed(note, "", LEFT, ImageUse.TILE), framed(image, "", FRAME, ImageUse.TILE));
        assertThat(page("/history?q=framed")).contains(framed(image, "", FRAME, ImageUse.TILE));
        assertThat(page("/history/" + point)).contains(framed(image, "", FRAME, ImageUse.TITLE));
    }

    @Test
    void anImageThatIsNotStoredAnyMoreShowsWithoutFraming() throws Exception {
        UUID missing = UUID.randomUUID();
        jdbc.update("update dcis_mission set image_url = ? where id = ?", "/images/" + missing, DcisUiData.MISSION);

        assertThat(page("/missions/" + DcisUiData.MISSION))
                .contains("<img src=\"/images/" + missing + "\" alt=\"\" referrerpolicy=\"no-referrer\">")
                .doesNotContain("torg-framed-image");
    }

    @Test
    void aListReadsTheFramingsOfAllItsImagesWithOneQuery() throws Exception {
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        page("/operative");
        long without = statements(statistics);
        attach("dcis_operative", "portrait_url", DcisUiData.OPERATIVE_A1, LEFT);
        long one = statements(statistics);
        for (int i = 1; i <= DcisUiData.LONG_NAME_OPERATIVES; i++) {
            attach("dcis_operative", "portrait_url", DcisUiData.longNameOperative(i), FRAME);
        }
        long many = statements(statistics);

        assertThat(one).isEqualTo(without + 1);
        assertThat(many).isEqualTo(one);
        assertThat(page("/operative").split("torg-framed-image", -1).length - 1).isGreaterThan(5);
    }

    private long statements(final Statistics statistics) throws Exception {
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        try {
            page("/operative");
            return statistics.getPrepareStatementCount();
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    @Test
    void theFormOfADecisionPointStoresTheFramingOfAnUploadAndOfTheStoredImage() throws Exception {
        UUID point = points.insert("SYN framed form", SEED_FROM, SEED_TO, false, DcisUiData.FACTION_SLUG);
        assertThat(page("/history/" + point + "/edit")).contains("name=\"imageFramingMode\" value=\"FRAME\"",
                "data-aspect=\"16/9\"");

        mvc.perform(pointForm(point).file(new MockMultipartFile("imageFile", "a.png", "image/png",
                        TestImages.png(WIDTH, HEIGHT))).param("imageFramingMode", "FOCAL_POINT")
                .param("imageFramingFocalX", "0").param("imageFramingFocalY", "50")).andExpect(status().isSeeOther());
        UUID image = jdbc.queryForObject("select image_id from dcis_decision_point where id = ?", UUID.class, point);
        uploads.add(image);
        assertThat(framingOf(image)).isEqualTo(LEFT);

        mvc.perform(pointForm(point).param("image", image.toString()).param("imageFramingMode", "FRAME")
                .param("imageFramingFocalX", "50").param("imageFramingFocalY", "50")
                .param("imageFramingCropX", "25").param("imageFramingCropY", "25")
                .param("imageFramingCropWidth", "50").param("imageFramingCropHeight", "50"))
                .andExpect(status().isSeeOther());
        assertThat(framingOf(image)).isEqualTo(FRAME);

        // Another stored image keeps its own framing: the form did not preview it.
        UUID other = upload(LEFT);
        mvc.perform(pointForm(point).param("image", other.toString()).param("imageFramingMode", "FOCAL_POINT")
                .param("imageFramingFocalX", "90").param("imageFramingFocalY", "90"))
                .andExpect(status().isSeeOther());
        assertThat(framingOf(other)).isEqualTo(LEFT);
    }

    @Test
    void theOtherFormsStoreTheFramingOfTheStoredImageOnlyAndNotOfATypedAddress() throws Exception {
        String today = LocalDate.now(ZoneOffset.UTC).toString();
        Map<String, String> mission = Map.of("name", "SYN framed mission", "description", "Invented.",
                "start", today, "period", "P1M", "successCriteria", "One", "goodSuccessCriteria", "Two",
                "outstandingSuccessCriteria", "Three", "factions", DcisUiData.FACTION_SLUG);
        Map<String, String> report = Map.of("name", "SYN framed report", "date", today, "success", "GOOD");
        Map<String, String> note = Map.of("name", "SYN framed note", "description", "Invented.",
                "publishDate", today, "start", today, "period", "P1M", "factions", DcisUiData.FACTION_SLUG);
        Map<String, String> operative = Map.of("name", "SYN Framed Operative", "cosm", "core-earth");

        framesOnlyTheStoredImage("/missions/", "dcis_mission", "image", DcisUiData.MISSION, mission);
        framesOnlyTheStoredImage("/reports/", "dcis_report", "image", DcisUiData.REPORT, report);
        framesOnlyTheStoredImage("/notes-to-operatives/", "dcis_note_to_operatives", "image", DcisUiData.note(1), note);
        framesOnlyTheStoredImage("/operative/", "dcis_operative", "portrait", DcisUiData.OPERATIVE_A1, operative);
    }

    private void framesOnlyTheStoredImage(final String path, final String table, final String field, final UUID object,
                                          final Map<String, String> values) throws Exception {
        UUID stored = attach(table, field + "_url", object, FRAME);
        submitFraming(path, table, field, object, stored, values);
        assertThat(framingOf(stored)).as("the stored image of " + path).isEqualTo(LEFT);

        // The form did not preview another image whose address the user typed: it keeps its own framing.
        UUID typed = upload(FRAME, own);
        submitFraming(path, table, field, object, typed, values);
        assertThat(framingOf(typed)).as("the typed address of " + path).isEqualTo(FRAME);
    }

    private void submitFraming(final String path, final String table, final String field, final UUID object,
                               final UUID image, final Map<String, String> values) throws Exception {
        boolean published = "dcis_mission".equals(table) && Boolean.TRUE.equals(jdbc.queryForObject(
                "select published from dcis_mission where id = ?", Boolean.class, object));
        MockMultipartHttpServletRequestBuilder form = multipart(path + object + "/edit");
        values.forEach(form::param);
        if (values.containsKey("publishDate")) {
            form.param("shownPublishDate", jdbc.queryForObject("select publish_date from " + table + " where id = ?",
                    OffsetDateTime.class, object).toInstant().toString());
        }
        mvc.perform(form.with(orga).with(csrf()).sessionAttr(FactionSelection.ATTRIBUTE, DcisUiData.FACTION_SLUG)
                        .param("shownPublished", String.valueOf(published)).param(field + "Url", "/images/" + image)
                        .param(field + "FramingMode", "FOCAL_POINT").param(field + "FramingFocalX", "0")
                        .param(field + "FramingFocalY", "50")).andExpect(status().is3xxRedirection());
        // An operative of another user gets a copy of the image.
        ImageUrls.idOf(jdbc.queryForObject("select " + field + "_url from " + table + " where id = ?", String.class,
                object)).ifPresent(uploads::add);
    }

    private MockMultipartHttpServletRequestBuilder pointForm(final UUID point) {
        MockMultipartHttpServletRequestBuilder form = multipart("/history/" + point + "/edit");
        form.with(orga).with(csrf()).param("name", "SYN framed form")
                .param("shortDescription", "Invented.").param("earliestStart", "2026-01-01")
                .param("target", "2099-06-30").param("factions", DcisUiData.FACTION_SLUG);
        return form;
    }

    private ImageFraming framingOf(final UUID image) {
        return imageQuery.findDetails(image).orElseThrow().getFraming();
    }

    @Test
    void onlyTheSymbolImageOfAFactionIsCut() throws Exception {
        String path = "/factions/" + DcisUiData.FACTION_SLUG;
        UUID faction = jdbc.queryForObject("select id from dcis_faction where slug = ?", UUID.class,
                DcisUiData.FACTION_SLUG);
        factionImages.changeImages(faction, List.of(
                FactionImageChange.upload(FactionImageKind.LOGO, TestImages.png(WIDTH, HEIGHT), "SYN logo"),
                FactionImageChange.upload(FactionImageKind.SYMBOL, TestImages.png(WIDTH, HEIGHT), "SYN symbol")), null,
                new OperativeCaller("syn-orga", Set.of("ORGA")));
        UUID symbol = jdbc.queryForObject("select symbol_image_id from dcis_faction where slug = ?", UUID.class,
                DcisUiData.FACTION_SLUG);
        UUID logo = jdbc.queryForObject("select logo_image_id from dcis_faction where slug = ?", UUID.class,
                DcisUiData.FACTION_SLUG);
        uploads.addAll(List.of(symbol, logo));
        images.frame(symbol, LEFT, new ImageCaller(null, true));

        assertThat(framingOf(logo)).isNull();
        assertThat(page(path)).contains(framed(symbol, "SYN symbol", LEFT, ImageUse.SYMBOL),
                "<img class=\"img-fluid dcis-faction-image\" src=\"/images/" + logo + "\" alt=\"SYN logo\">",
                "<img class=\"dcis-brand-logo\" src=\"/images/" + logo + "\"");
    }
}
