/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Fact;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static de.paladinsinn.torg.core.security.web.WebFixtures.EN;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The names on the profile pages (ADR-064): the changeable name beside the user name of the single sign-on, and the roles
 * of a single campaign with the name of the campaign.
 */
class UserProfileNamesTest {
    private static final RoleScopeNames CAMPAIGNS = (family, scope, locale) ->
            "syn-campaign".equals(scope) ? Optional.of("SYN Campaign") : Optional.empty();

    @Test
    void theDetailsStartWithTheNameBeforeTheUserName() {
        var view = WebFixtures.views(false).detail(new MockHttpServletRequest(), WebFixtures.owner(),
                new SecurityCaller(WebFixtures.OWNER_ID, WebFixtures.ISSUER, "owner", Set.of()), EN, null, List.of(),
                null, Map.of());

        assertThat(view.facts()).startsWith(new Fact("Name", "Name owner", false),
                new Fact("User name", "user-owner", true));
    }

    @Test
    void theFormSaysWhereTheNameAppears() {
        var engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-user-profile-names-test-classes"), ContentType.Html,
                UserProfileNamesTest.class.getClassLoader());
        var view = WebFixtures.views(false).form(new MockHttpServletRequest(), WebFixtures.owner(), EN, null, List.of(),
                List.of());
        var html = new StringOutput();

        engine.render("torg/user-profile/form.jte", Map.of("view", view, "t", EN), html);

        assertThat(html.toString()).contains("aria-describedby=\"torg-up-name-hint\"",
                "id=\"torg-up-name-hint\">This name appears in the menu. The user name comes from the sign-in.");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            en | orga  | Organisation of the campaign SYN Campaign | Organisation of single campaigns
            en | judge | Judge of the campaign SYN Campaign        | Judges of single campaigns
            de | orga  | Organisation der Kampagne SYN Campaign    | Organisation einzelner Kampagnen
            de | judge | Schiedsrichter der Kampagne SYN Campaign  | Schiedsrichter einzelner Kampagnen
            fr | orga  | Organisation de la campagne SYN Campaign  | Organisation de certaines campagnes
            fr | judge | Arbitre de la campagne SYN Campaign       | Arbitres de certaines campagnes
            es | orga  | Organización de la campaña SYN Campaign   | Organización de campañas concretas
            es | judge | Árbitro de la campaña SYN Campaign        | Árbitros de campañas concretas
            """)
    void theRolesOfACampaignHaveTexts(final String language, final String family, final String role,
                                      final String group) {
        var texts = UserProfileTexts.forLocale(Locale.forLanguageTag(language));

        assertThat(texts.role(family + "/syn-campaign", CAMPAIGNS)).isEqualTo(role);
        assertThat(texts.role(family + "/unknown", CAMPAIGNS)).isEqualTo(role.replace("SYN Campaign", "unknown"));
        assertThat(texts.family(family)).isEqualTo(group);
    }
}
