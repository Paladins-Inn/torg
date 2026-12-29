/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaChangeLogAdapter;
import de.paladinsinn.torg.dcis.application.service.HistoryChangeService;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ChangeLogPort;
import de.paladinsinn.torg.core.persistence.history.ChangeLog;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.CosmPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.application.service.FactionService;
import de.paladinsinn.torg.dcis.application.service.HistoryService;
import de.paladinsinn.torg.dcis.application.service.TitleImages;
import de.paladinsinn.torg.dcis.application.service.OperativeOwnerService;
import de.paladinsinn.torg.dcis.application.service.OperativeService;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaFactionPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaHistoryPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaOperativePersistenceAdapter;
import de.paladinsinn.torg.dcis.data.mapper.FactionEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.HistoryEntryEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.OperativeEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.FactionRepository;
import de.paladinsinn.torg.dcis.data.repository.HistoryEntryRepository;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.domain.model.FactionNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.OperativeNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.OperativeProfilePolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wires the framework-free DCIS use cases with their driven adapters (hexagonal architecture, ADR-005, ADR-033).
 */
@Configuration(proxyBeanMethods = false)
public class OperativeConfiguration {
    /**
     * @return the clock used by the use cases.
     */
    @Bean
    public Clock dcisClock() {
        return Clock.systemUTC();
    }

    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @return the persistence adapter of the history entries (ADR-053).
     */
    @Bean
    public JpaHistoryPersistenceAdapter historyPersistenceAdapter(
            final HistoryEntryRepository repository, final HistoryEntryEntityMapper mapper) {
        return new JpaHistoryPersistenceAdapter(repository, mapper);
    }

    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @return the persistence adapter.
     */
    @Bean
    public JpaOperativePersistenceAdapter operativePersistenceAdapter(
            final OperativeRepository repository, final OperativeEntityMapper mapper) {
        return new JpaOperativePersistenceAdapter(repository, mapper);
    }

    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository of the factions.
     * @param mapper     the entity mapper.
     * @param operatives the Spring Data repository of the operatives, to count the operatives of a faction.
     * @return the persistence adapter of the factions (ADR-043).
     */
    @Bean
    public JpaFactionPersistenceAdapter factionPersistenceAdapter(
            final FactionRepository repository, final FactionEntityMapper mapper,
            final OperativeRepository operatives) {
        return new JpaFactionPersistenceAdapter(repository, mapper, operatives);
    }

    /**
     * @param history   the persistence of the history entries.
     * @param dcisClock the clock.
     * @return the history use cases ({@code HistoryQuery}, {@code HistoryCommand}, ADR-053), with the English texts
     *         of the entries.
     */
    @Bean
    public HistoryService historyService(final HistoryPersistencePort history, final Clock dcisClock,
            final DcisEventPort events) {
        return new HistoryService(history, new EnglishHistoryTextAdapter(), dcisClock, events);
    }

    /**
     * @param changeLog the change log of torg-persistence (ADR-066).
     * @return the adapter that reads the changes of the DCIS data objects.
     */
    @Bean
    public ChangeLogPort changeLogPort(final ChangeLog changeLog) {
        return new JpaChangeLogAdapter(changeLog);
    }

    /**
     * @param history    the persistence of the history.
     * @param changeLog  the change log of the data objects.
     * @param operatives the persistence of the operatives, for the names and the own operatives of a reader.
     * @param missions   the persistence of the missions, for the names.
     * @param profiles   the persistence of the user profiles, for the names.
     * @param dcisClock  the clock.
     * @param arbitrations the persistence of the arbitrations, for the names of their participants.
     * @return the use case that compares the values before and after a history entry (ADR-053, ADR-066).
     */
    @Bean
    public HistoryChangeService historyChangeService(
            final HistoryPersistencePort history, final ChangeLogPort changeLog,
            final OperativePersistencePort operatives, final MissionPersistencePort missions,
            final UserProfilePersistencePort profiles, final Clock dcisClock,
            final ArbitrationPersistencePort arbitrations) {
        return new HistoryChangeService(history, changeLog, operatives, missions, profiles, dcisClock, arbitrations);
    }

    /**
     * @param images   the image use cases of the shared image function.
     * @param profiles the persistence of the user profiles, for the user name of the owner of an operative.
     * @param query    the image queries of the shared image function, for the owner of an uploaded image.
     * @return the adapter removing uploaded portraits.
     */
    @Bean
    public OperativePortraitPort operativePortraitPort(
            final ImageCommand images, final UserProfilePersistencePort profiles, final ImageQuery query) {
        return new ImageBackedPortraitAdapter(images, profiles, query);
    }

    /**
     * @param persistence the persistence port.
     * @param catalog     the known factions and cosms.
     * @param titleImages the rules of the title images and portraits (ADR-042).
     * @param history     the history use cases.
     * @param events     the publisher of the domain events; its listeners write the history.
     * @param dcisClock   the clock.
     * @return the operative use cases ({@code OperativeQuery}, {@code OperativeCommand}).
     */
    @Bean
    public OperativeService operativeService(
            final OperativePersistencePort persistence,
            final CatalogReferencePort catalog,
            final TitleImages titleImages,
            final HistoryService history,
            final DcisEventPort events,
            final Clock dcisClock) {
        return new OperativeService(persistence, catalog, titleImages, new OperativeNamingPolicy(),
                new OperativeProfilePolicy(), history, events, dcisClock);
    }

    /**
     * @param operatives the persistence of the operatives.
     * @param profiles   the persistence of the user profiles, for the new owner.
     * @param titleImages the rules of the portraits, for the hand-over to the new owner (ADR-042).
     * @param events    the publisher of the domain events; its listeners write the history.
     * @param dcisClock  the clock.
     * @return the use case that assigns an operative to another owner ({@code OperativeOwnerCommand},
     *         {@code OperativeOwnerQuery}, ADR-041).
     */
    @Bean
    public OperativeOwnerService operativeOwnerService(
            final OperativePersistencePort operatives, final UserProfilePersistencePort profiles,
            final TitleImages titleImages, final DcisEventPort events, final Clock dcisClock) {
        return new OperativeOwnerService(operatives, profiles, titleImages, events, dcisClock);
    }

    /**
     * @param images     the stored images.
     * @param references the data objects that use an image, so that a used image is never deleted (ADR-042).
     * @return the rules of the title images of missions, reports, and notes to operatives and of the portraits of
     *         operatives (ADR-042).
     */
    @Bean
    public TitleImages titleImages(final OperativePortraitPort images, final ImageReferencePort references) {
        return new TitleImages(images, references);
    }

    /**
     * @param factions   the persistence of the factions.
     * @param properties the configured cosms.
     * @return the reference lists: the factions of the table and the configured cosms (ADR-043).
     */
    @Bean
    public CatalogReferencePort catalogReferencePort(
            final FactionPersistencePort factions, final CosmPersistencePort cosms) {
        return new PersistedCatalogReferenceAdapter(factions, cosms);
    }

    /**
     * @param persistence the persistence of the factions.
     * @param catalog     the known cosms.
     * @param events     the publisher of the domain events; its listeners write the history.
     * @param dcisClock   the clock.
     * @return the faction use cases ({@code FactionQuery}, {@code FactionCommand}, ADR-043).
     */
    @Bean
    public FactionService factionService(
            final FactionPersistencePort persistence, final CatalogReferencePort catalog,
            final DcisEventPort events, final Clock dcisClock) {
        return new FactionService(persistence, new FactionNamingPolicy(), catalog, events, dcisClock);
    }
}
