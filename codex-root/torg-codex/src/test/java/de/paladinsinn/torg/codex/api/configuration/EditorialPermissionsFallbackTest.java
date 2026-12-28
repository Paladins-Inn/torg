/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.out.CallerProductsPort;
import de.paladinsinn.torg.codex.application.port.out.CatalogAccessObserver;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.application.port.out.EditorialActorPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialReferenceLookup;
import de.paladinsinn.torg.codex.application.service.EditorialCatalogService;
import de.paladinsinn.torg.codex.application.service.EditorialRelationships;
import de.paladinsinn.torg.codex.application.service.EditorialSources;
import de.paladinsinn.torg.codex.application.service.EditorialTags;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaSpellListPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaSpellPersistenceAdapter;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.deck.DeckAccessPolicy;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Without editorial credentials (non-web contexts) the editorial wiring fails closed: no editorial permissions and no
 * acting editor are available, so editorial searches find nothing and creations are denied.
 */
class EditorialPermissionsFallbackTest {

    private static final UUID EDITOR = UUID.fromString("00000000-0000-0000-0000-0000000000ed");

    private final DefaultListableBeanFactory noBeans = new DefaultListableBeanFactory();
    private final ObjectProvider<EditorialPermissionsPort> noPermissions =
            noBeans.getBeanProvider(EditorialPermissionsPort.class);
    private final ObjectProvider<EditorialActorPort> noActors = noBeans.getBeanProvider(EditorialActorPort.class);

    @Test
    void restrictedQueriesWithoutEditorialPermissionsFindNothingForEditors() {
        CatalogQueryConfiguration configuration = new CatalogQueryConfiguration(mock(CallerProductsPort.class),
                mock(CatalogAccessObserver.class), mock(CatalogUsageObserver.class), noPermissions,
                new CatalogAccessPolicy(), new DeckAccessPolicy());
        CatalogPersistencePort<Cosm> cosms = mock();
        JpaSpellListPersistenceAdapter spellLists = mock();

        RestrictedCatalogQuery<?> cosmQuery = configuration.cosmCatalogQuery(cosms);
        RestrictedCatalogQuery<?> spellListQuery =
                configuration.spellListCatalogQuery(spellLists, mock(JpaSpellPersistenceAdapter.class));

        assertThat(cosmQuery.editorialSearch("", 0, 10).items()).isEmpty();
        assertThat(cosmQuery.editorialDetail(EDITOR)).isEmpty();
        assertThat(spellListQuery.editorialSearch("", 0, 10).items()).isEmpty();
        verifyNoInteractions(cosms, spellLists);
    }

    @Test
    void editorialCatalogWithoutPermissionsAndActorDeniesCreations() {
        EditorialCatalogConfiguration configuration = new EditorialCatalogConfiguration();
        EditorialCatalogWritePort writer = mock(EditorialCatalogWritePort.class);

        EditorialCatalogService catalog = configuration.editorialCatalog(mock(EditorialSources.class), noPermissions,
                noActors, writer, mock(EditorialReferenceLookup.class),
                mock(EditorialRelationships.class),
                EditorialTags.NONE,
                event -> { });

        assertThatThrownBy(() -> catalog.fields(CatalogArea.SPELL.slug(), null))
                .isInstanceOfSatisfying(EditorialCatalogException.class,
                        denied -> assertThat(denied.reason()).isEqualTo(EditorialCatalogException.Reason.DENIED));
        verifyNoInteractions(writer);
    }
}
