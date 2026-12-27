/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * The closed lists of scopes of the role catalogue (ADR-064): from {@code torg.security.roles.scopes} and from the
 * {@link RoleScopeSource} beans of the application, at most one list per family. The scopes are synthetic.
 */
class TorgSecurityRoleScopesConfigurationTest {
    private final TorgSecurityAutoConfiguration configuration = new TorgSecurityAutoConfiguration();

    private static TorgSecurityProperties properties() {
        TorgSecurityProperties properties = new TorgSecurityProperties();
        properties.getRoles().setFixed(List.of("editor"));
        properties.getRoles().setScoped(Map.of("editor", "ROLE_EDITOR_", "authors", "ROLE_AUTHOR_"));
        return properties;
    }

    private RoleCatalogue catalogue(final TorgSecurityProperties properties, final RoleScopeSource... sources) {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        for (int i = 0; i < sources.length; i++) {
            beans.addBean("source" + i, sources[i]);
        }
        return configuration.torgRoleCatalogueWithSources(properties, beans.getBeanProvider(RoleScopeSource.class));
    }

    @Test
    void theConfiguredListClosesAFamily() {
        TorgSecurityProperties properties = properties();
        properties.getRoles().setScopes(Map.of("editor", List.of("syn-faction")));

        RoleCatalogue catalogue = catalogue(properties);

        assertThat(catalogue.closedScopes("editor")).contains(Set.of("syn-faction"));
        assertThat(catalogue.isKnown("editor/syn-faction")).isTrue();
        assertThat(catalogue.isKnown("editor/other")).isFalse();
        assertThat(catalogue.isKnown("authors/other")).isTrue();
        assertThat(configuration.torgRoleCatalogue(properties).isKnown("editor/other")).isFalse();
    }

    @Test
    void aSourceOfTheApplicationClosesAFamily() {
        RoleCatalogue catalogue = catalogue(properties(), () -> Map.of("editor", List.of("delphi-council")),
                () -> Map.of("authors", Set.of("syn-author")));

        assertThat(catalogue.closedScopes("editor")).contains(Set.of("delphi-council"));
        assertThat(catalogue.closedScopes("authors")).contains(Set.of("syn-author"));
        assertThat(catalogue(properties()).closedScopes("editor")).isEmpty();
    }

    @Test
    void twoListsOfOneFamilyStopTheStart() {
        TorgSecurityProperties properties = properties();
        properties.getRoles().setScopes(Map.of("editor", List.of("syn-faction")));

        assertThatIllegalArgumentException().isThrownBy(() -> catalogue(properties,
                () -> Map.of("editor", List.of("delphi-council"))));
        assertThatIllegalArgumentException().isThrownBy(() -> catalogue(properties(),
                () -> Map.of("editor", List.of("a")), () -> Map.of("editor", List.of("b"))));
    }
}
