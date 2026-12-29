/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.api.events.codex.CodexCatalogEventListener;
import de.paladinsinn.torg.dcis.application.port.in.CodexCosmCommand;
import de.paladinsinn.torg.dcis.application.port.in.CodexFactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageCommand;
import de.paladinsinn.torg.dcis.application.port.out.CosmPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.service.CodexCosmService;
import de.paladinsinn.torg.dcis.application.service.CodexFactionService;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaCosmPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.mapper.CosmEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.CosmRepository;
import de.paladinsinn.torg.dcis.domain.model.FactionNamingPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Wires the factions and the cosms that the DCIS takes over from the Torg Codex (ADR-003, ADR-043). */
@Configuration(proxyBeanMethods = false)
public class CodexCatalogConfiguration {
    @Bean
    JpaCosmPersistenceAdapter cosmPersistenceAdapter(final CosmRepository repository, final CosmEntityMapper mapper) {
        return new JpaCosmPersistenceAdapter(repository, mapper);
    }

    @Bean
    CodexCosmService codexCosmService(final CosmPersistencePort cosms, final Clock dcisClock) {
        return new CodexCosmService(cosms, dcisClock);
    }

    @Bean
    CodexFactionService codexFactionService(final FactionPersistencePort factions, final CosmPersistencePort cosms,
                                            final DcisEventPort events, final Clock dcisClock) {
        return new CodexFactionService(factions, cosms, new FactionNamingPolicy(), events, dcisClock);
    }

    @Bean
    CodexCatalogEventListener codexCatalogEventListener(final CodexFactionCommand factions, final CodexCosmCommand cosms,
                                                        final FactionImageCommand images) {
        return new CodexCatalogEventListener(factions, cosms, images);
    }
}
