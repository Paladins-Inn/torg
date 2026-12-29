/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.security.autoconfigure.TorgSecurityProperties;
import de.paladinsinn.torg.dcis.application.port.in.CampaignQuery;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The role groups of a campaign (ADR-056, ADR-062): a closed list, known to the profiles, and without any right. */
class CampaignRolesTest {
    private final CampaignObjectConfiguration configuration = new CampaignObjectConfiguration();
    private final CampaignProperties properties = DcisConfigurationFiles.binder("application.yaml")
            .bind("dcis.campaign", CampaignProperties.class).get();

    @Test
    void onlyTheConfiguredCampaignsAreScopes() {
        TorgSecurityProperties security = DcisConfigurationFiles.binder("application.yaml")
                .bind("torg.security", TorgSecurityProperties.class).get();

        assertThat(properties.current()).isEqualTo("delphi-council");
        assertThat(security.getRoles().getScoped()).containsOnlyKeys("orga", "judge");
        assertThat(configuration.campaignRoleScopes(properties).closedScopes()).isEqualTo(java.util.Map.of("orga",
                List.of("delphi-council"), "judge", List.of("delphi-council")));
        assertThat(security.getRolePolicy().getGrants().get("orga")).containsExactly("judge", "judge/*");
        assertThat(security.getRolePolicy().getGrants().get("admin")).contains("orga/*", "judge/*");
    }

    @Test
    void theyAreNoRolesOfTheDcis() {
        assertThat(UserRole.allOf(Set.of("orga/delphi-council", "judge/delphi-council"))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "No Slug"})
    void theListNeedsSlugs(final String slug) {
        List<String> slugs = slug.isEmpty() ? List.of() : List.of(slug);

        assertThatIllegalArgumentException().isThrownBy(() -> new CampaignProperties(slugs));
    }

    @Test
    void theProfilePagesNameTheCampaign() {
        CampaignQuery campaigns = mock(CampaignQuery.class);
        when(campaigns.current()).thenReturn(Optional.of(Campaign.builder().slug("delphi-council").name("SYN Campaign").build()));
        var names = configuration.campaignRoleScopeNames(campaigns);

        assertThat(names.nameOf("orga", "delphi-council", Locale.UK)).contains("SYN Campaign");
        assertThat(names.nameOf("orga", "other", Locale.UK)).isEmpty();
    }
}
