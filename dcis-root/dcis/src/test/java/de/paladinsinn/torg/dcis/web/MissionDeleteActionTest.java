/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.MissionDetailView;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The detail page of a mission offers the delete action with its confirmation only to {@code ORGA} and {@code ADMIN}
 * (decision of 2026-12-24), and only for an active mission. {@code JUDGE} edits and restores, but does not delete.
 */
class MissionDeleteActionTest {
    private static final UUID MISSION_ID = UUID.fromString("a3f10000-0000-4000-8000-0000000000e1");
    private static final OffsetDateTime START = OffsetDateTime.of(2026, 3, 14, 18, 30, 0, 0, ZoneOffset.UTC);
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"));
    private static final OperativeCaller ADMIN = new OperativeCaller("admin", Set.of("ADMIN"));
    private static final OperativeCaller JUDGE = new OperativeCaller("judge", Set.of("JUDGE"));
    private static final OperativeCaller COMMANDER = new OperativeCaller("cmd", Set.of("COMMANDER"));
    private static final String DELETE_BUTTON = "data-bs-target=\"#dcis-delete-modal\"";

    private final TemplateEngine engine = TemplateEngine.createPrecompiled(ContentType.Html);
    private final MessageLocalizer t = TestLocalizer.create();
    private final CatalogReferencePort catalog = new CatalogReferencePort() {
        @Override
        public List<String> factions() {
            return List.of(ReportsWebFixtures.HOME);
        }

        @Override
        public List<String> cosms() {
            return List.of("core-earth");
        }
    };
    private BriefingViewMapper mapper;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        mapper = new BriefingViewMapper(t, new Factions(catalog, ReportsWebFixtures.HOME), mock(HistoryQuery.class),
                new FormDates(new TorgI18nProperties()), new TileViewMapper(t), mock(TileImageQuery.class));
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static Mission.MissionBuilder mission() {
        return Mission.builder().id(MISSION_ID).version(3).name("Invented Mission").description("Invented text.")
                .faction(ReportsWebFixtures.HOME).start(START).published(true).successCriteria("S")
                .goodSuccessCriteria("G").outstandingSuccessCriteria("O");
    }

    private MissionDetailView view(final Mission mission, final OperativeCaller caller) {
        return mapper.missionDetail(ReportsWebFixtures.frame(t, true), mission, caller, List.of(), List.of(),
                List.of(), List.of());
    }

    private String render(final MissionDetailView view) {
        StringOutput output = new StringOutput();
        engine.render("dcis/pages/missionDetail.jte", Map.<String, Object>of("view", view), output);
        return output.toString();
    }

    @Test
    void orgaAndAdminGetTheDeleteActionWithItsConfirmation() {
        for (OperativeCaller caller : List.of(ORGA, ADMIN)) {
            MissionDetailView view = view(mission().build(), caller);
            assertThat(view.canDelete()).as(caller.logId()).isTrue();

            String html = render(view);
            assertThat(html).as(caller.logId()).contains(DELETE_BUTTON)
                    .contains("id=\"dcis-delete-modal\"")
                    .contains("action=\"/ctx/missions/" + MISSION_ID + "/delete\"")
                    .contains("value=\"token-1\"")
                    .contains(t.text("mission.confirm.delete.title"))
                    .contains(t.text("mission.confirm.delete.text"));
        }
    }

    @Test
    void judgeAndOtherRolesGetNoDeleteAction() {
        MissionDetailView judge = view(mission().build(), JUDGE);
        assertThat(judge.canEdit()).isTrue();
        assertThat(judge.canDelete()).isFalse();
        assertThat(render(judge)).contains("/missions/" + MISSION_ID + "/edit").doesNotContain(DELETE_BUTTON)
                .doesNotContain("dcis-delete-modal");

        MissionDetailView commander = view(mission().build(), COMMANDER);
        assertThat(commander.canDelete()).isFalse();
        assertThat(render(commander)).doesNotContain("dcis-delete-modal");

        assertThat(view(mission().build(), OperativeCaller.anonymous()).canDelete()).isFalse();
    }

    @Test
    void aDeletedMissionOffersRestoreButNoDelete() {
        MissionDetailView deleted = view(mission().deleted(START).build(), ORGA);

        assertThat(deleted.canDelete()).isFalse();
        assertThat(render(deleted)).contains("/missions/" + MISSION_ID + "/restore")
                .doesNotContain("dcis-delete-modal");
    }

    @Test
    void theConfirmationIsTranslatedInEveryLanguage() {
        for (Locale locale : List.of(Locale.UK, Locale.GERMAN, Locale.FRENCH, Locale.forLanguageTag("es-ES"))) {
            LocaleContextHolder.setLocale(locale);
            assertThat(t.text("mission.confirm.delete.title")).as(locale.toString())
                    .isNotBlank().isNotEqualTo("mission.confirm.delete.title");
            assertThat(t.text("mission.confirm.delete.text")).as(locale.toString())
                    .isNotBlank().isNotEqualTo("mission.confirm.delete.text");
        }
    }
}
