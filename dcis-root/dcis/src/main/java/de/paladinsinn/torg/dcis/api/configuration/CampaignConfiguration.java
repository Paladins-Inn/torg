/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.application.service.TileImageService;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.CampaignQuery;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.BriefingHandlerBlockPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.DebriefPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.NoteToOperativesPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ReportPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.service.ActivityService;
import de.paladinsinn.torg.dcis.application.service.BriefingHandlerBlockService;
import de.paladinsinn.torg.dcis.application.service.BriefingService;
import de.paladinsinn.torg.dcis.application.service.BulletinBoardService;
import de.paladinsinn.torg.dcis.application.service.DebriefService;
import de.paladinsinn.torg.dcis.application.service.TitleImages;
import de.paladinsinn.torg.dcis.application.service.MissionService;
import de.paladinsinn.torg.dcis.application.service.NoteToOperativesService;
import de.paladinsinn.torg.dcis.application.service.ParticipationRestrictionService;
import de.paladinsinn.torg.dcis.application.service.ParticipationRestrictions;
import de.paladinsinn.torg.dcis.application.service.ReportService;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaBriefingHandlerBlockAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaBriefingPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaDebriefPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaImageReferenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaMissionPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaNoteToOperativesPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaReportPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.mapper.BriefingEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.BriefingHandlerBlockEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.DebriefEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.MissionEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.NoteToOperativesEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.ReportEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.BriefingHandlerBlockRepository;
import de.paladinsinn.torg.dcis.data.repository.BriefingRepository;
import de.paladinsinn.torg.dcis.data.repository.DebriefRepository;
import de.paladinsinn.torg.dcis.data.repository.DecisionPointRepository;
import de.paladinsinn.torg.dcis.data.repository.FactionRepository;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import de.paladinsinn.torg.dcis.domain.model.BriefingPolicy;
import de.paladinsinn.torg.dcis.domain.model.DebriefPolicy;
import de.paladinsinn.torg.dcis.domain.model.MissionPolicy;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperativesPolicy;
import de.paladinsinn.torg.dcis.domain.model.ParticipationRestrictionPolicy;
import de.paladinsinn.torg.dcis.domain.model.ReportPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wires the framework-free DCIS use cases of the campaign objects with their driven adapters (hexagonal architecture,
 * ADR-005, ADR-033): missions, briefings with the registrations of the operatives, debriefs, reports, and notes to
 * operatives. Each service is the only implementation of its query and command port, so both ports stay injectable by
 * type. The clock, the history use cases, and the reference lists come from {@link OperativeConfiguration}.
 */
@Configuration(proxyBeanMethods = false)
public class CampaignConfiguration {
    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @return the persistence adapter of the missions.
     */
    @Bean
    public JpaMissionPersistenceAdapter missionPersistenceAdapter(
            final MissionRepository repository, final MissionEntityMapper mapper) {
        return new JpaMissionPersistenceAdapter(repository, mapper);
    }

    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @return the persistence adapter of the briefings and their registrations.
     */
    @Bean
    public JpaBriefingPersistenceAdapter briefingPersistenceAdapter(
            final BriefingRepository repository, final BriefingEntityMapper mapper) {
        return new JpaBriefingPersistenceAdapter(repository, mapper);
    }

    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @return the persistence adapter of the handlers blocked from the briefings (ADR-056).
     */
    @Bean
    public JpaBriefingHandlerBlockAdapter briefingHandlerBlockAdapter(
            final BriefingHandlerBlockRepository repository, final BriefingHandlerBlockEntityMapper mapper) {
        return new JpaBriefingHandlerBlockAdapter(repository, mapper);
    }

    /**
     * @param profiles      the user profiles with their blacklists.
     * @param arbitrations  the arbitrations with their arbitration-blocklists.
     * @param handlerBlocks the handlers blocked from the briefings.
     * @return the participation restrictions of the gaming sessions of briefings and reports (ADR-056, ADR-060).
     */
    @Bean
    public ParticipationRestrictionService participationRestrictions(
            final UserProfilePersistencePort profiles,
            final ArbitrationPersistencePort arbitrations,
            final BriefingHandlerBlockPersistencePort handlerBlocks) {
        return new ParticipationRestrictionService(profiles, arbitrations, handlerBlocks,
                new ParticipationRestrictionPolicy());
    }

    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @return the persistence adapter of the debriefs.
     */
    @Bean
    public JpaDebriefPersistenceAdapter debriefPersistenceAdapter(
            final DebriefRepository repository, final DebriefEntityMapper mapper) {
        return new JpaDebriefPersistenceAdapter(repository, mapper);
    }

    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @return the persistence adapter of the reports.
     */
    @Bean
    public JpaReportPersistenceAdapter reportPersistenceAdapter(
            final ReportRepository repository, final ReportEntityMapper mapper) {
        return new JpaReportPersistenceAdapter(repository, mapper);
    }

    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @return the persistence adapter of the notes to operatives.
     */
    @Bean
    public JpaNoteToOperativesPersistenceAdapter noteToOperativesPersistenceAdapter(
            final NoteToOperativesRepository repository, final NoteToOperativesEntityMapper mapper) {
        return new JpaNoteToOperativesPersistenceAdapter(repository, mapper);
    }

    /**
     * @param operatives the repository of the operatives.
     * @param missions   the repository of the missions.
     * @param reports    the repository of the reports.
     * @param notes      the repository of the notes to operatives.
     * @param factions   the repository of the factions, whose images are uploads too (ADR-043).
     * @param points     the repository of the decision points (ADR-062).
     * @return the adapter that tells which data objects use an image (ADR-042).
     */
    @Bean
    public ImageReferencePort imageReferencePort(
            final OperativeRepository operatives,
            final MissionRepository missions,
            final ReportRepository reports,
            final NoteToOperativesRepository notes,
            final FactionRepository factions,
            final DecisionPointRepository points) {
        return new JpaImageReferenceAdapter(operatives, missions, reports, notes, factions, points);
    }

    /**
     * @param persistence the persistence of the missions.
     * @param catalog     the known factions.
     * @param events     the publisher of the domain events; its listeners write the history.
     * @param dcisClock   the clock.
     * @param titleImages the rules of the title images (ADR-042).
     * @param campaigns   the campaign; its current CED is the preset of a new object (ADR-062).
     * @return the mission use cases ({@code MissionQuery}, {@code MissionCommand}).
     */
    @Bean
    public MissionService missionService(
            final MissionPersistencePort persistence,
            final CatalogReferencePort catalog,
            final DcisEventPort events,
            final Clock dcisClock,
            final TitleImages titleImages,
            final CampaignQuery campaigns) {
        return new MissionService(persistence, catalog, new MissionPolicy(), events, dcisClock, titleImages, campaigns::currentCed);
    }

    /**
     * @param persistence the persistence of the briefings.
     * @param missions    the persistence of the missions.
     * @param operatives  the persistence of the operatives.
     * @param debriefs    the persistence of the debriefs.
     * @param catalog     the known factions.
     * @param events     the publisher of the domain events; its listeners write the history.
     * @param dcisClock   the clock.
     * @param campaigns   the campaign; its current CED is the preset of a new object (ADR-062).
     * @param restrictions the participation restrictions of the gaming sessions (ADR-056, ADR-060).
     * @return the briefing use cases ({@code BriefingQuery}, {@code BriefingCommand}).
     */
    @Bean
    @SuppressWarnings("java:S107") // the collaborators of the use cases
    public BriefingService briefingService(
            final BriefingPersistencePort persistence,
            final MissionPersistencePort missions,
            final OperativePersistencePort operatives,
            final DebriefPersistencePort debriefs,
            final CatalogReferencePort catalog,
            final DcisEventPort events,
            final Clock dcisClock,
            final CampaignQuery campaigns,
            final ParticipationRestrictions restrictions) {
        return new BriefingService(persistence, missions, operatives, debriefs, catalog, new BriefingPolicy(), events,
                dcisClock, campaigns::currentCed, restrictions);
    }

    /**
     * @param briefings   the briefing use cases, which decide whether the caller sees a briefing.
     * @param persistence the persistence of the briefings.
     * @param blocks      the persistence of the handler blocks.
     * @param operatives  the persistence of the operatives.
     * @param profiles    the user profiles, for the names of the handlers.
     * @param events      the publisher of the domain events; its listeners write the history.
     * @param dcisClock   the clock.
     * @return the use cases of the handlers blocked from a briefing ({@code BriefingHandlerBlockQuery},
     *         {@code BriefingHandlerBlockCommand}, ADR-056).
     */
    @Bean
    public BriefingHandlerBlockService briefingHandlerBlockService(
            final BriefingQuery briefings,
            final BriefingPersistencePort persistence,
            final BriefingHandlerBlockPersistencePort blocks,
            final OperativePersistencePort operatives,
            final UserProfilePersistencePort profiles,
            final DcisEventPort events,
            final Clock dcisClock) {
        return new BriefingHandlerBlockService(briefings, persistence, blocks, operatives, profiles, events,
                dcisClock);
    }

    /**
     * @param persistence the persistence of the debriefs.
     * @param briefings   the persistence of the briefings.
     * @param operatives  the persistence of the operatives.
     * @param catalog     the known factions.
     * @param events     the publisher of the domain events; its listeners write the history.
     * @param dcisClock   the clock.
     * @param campaigns   the campaign; its current CED is the preset of a new object (ADR-062).
     * @return the debrief use cases ({@code DebriefQuery}, {@code DebriefCommand}).
     */
    @Bean
    public DebriefService debriefService(
            final DebriefPersistencePort persistence,
            final BriefingPersistencePort briefings,
            final OperativePersistencePort operatives,
            final CatalogReferencePort catalog,
            final DcisEventPort events,
            final Clock dcisClock,
            final CampaignQuery campaigns) {
        return new DebriefService(persistence, briefings, operatives, catalog, new DebriefPolicy(), events,
                dcisClock, campaigns::currentCed);
    }

    /**
     * @param persistence the persistence of the reports.
     * @param notes       the persistence of the notes to operatives.
     * @param operatives  the persistence of the operatives.
     * @param catalog     the known factions.
     * @param events     the publisher of the domain events; its listeners write the history.
     * @param dcisClock   the clock.
     * @param titleImages the rules of the title images (ADR-042).
     * @param campaigns   the campaign; its current CED is the preset of a new object (ADR-062).
     * @param restrictions the participation restrictions of the gaming sessions (ADR-056, ADR-060).
     * @return the report use cases ({@code ReportQuery}, {@code ReportCommand}).
     */
    @Bean
    @SuppressWarnings("java:S107") // the collaborators of the use cases
    public ReportService reportService(
            final ReportPersistencePort persistence,
            final NoteToOperativesPersistencePort notes,
            final OperativePersistencePort operatives,
            final CatalogReferencePort catalog,
            final DcisEventPort events,
            final Clock dcisClock,
            final TitleImages titleImages,
            final CampaignQuery campaigns,
            final ParticipationRestrictions restrictions) {
        return new ReportService(persistence, notes, operatives, catalog, new ReportPolicy(), events, dcisClock,
                titleImages, campaigns::currentCed, restrictions);
    }

    /**
     * @param persistence the persistence of the notes to operatives.
     * @param reports     the persistence of the reports.
     * @param operatives  the persistence of the operatives.
     * @param catalog     the known factions.
     * @param events     the publisher of the domain events; its listeners write the history.
     * @param dcisClock   the clock.
     * @param titleImages the rules of the title images (ADR-042).
     * @param campaigns   the campaign; its current CED is the preset of a new object (ADR-062).
     * @return the use cases of the notes to operatives ({@code NoteToOperativesQuery},
     *         {@code NoteToOperativesCommand}).
     */
    @Bean
    public NoteToOperativesService noteToOperativesService(
            final NoteToOperativesPersistencePort persistence,
            final ReportPersistencePort reports,
            final OperativePersistencePort operatives,
            final CatalogReferencePort catalog,
            final DcisEventPort events,
            final Clock dcisClock,
            final TitleImages titleImages,
            final CampaignQuery campaigns) {
        return new NoteToOperativesService(persistence, reports, operatives, catalog, new NoteToOperativesPolicy(),
                events, dcisClock, titleImages, campaigns::currentCed);
    }

    /**
     * @param briefings the persistence of the briefings.
     * @param reports   the persistence of the reports.
     * @param missions  the persistence of the missions.
     * @param notes     the persistence of the notes to operatives.
     * @return the lookup of the images of the tiles.
     */
    @Bean
    public TileImageService tileImageService(
            final BriefingPersistencePort briefings, final ReportPersistencePort reports,
            final MissionPersistencePort missions, final NoteToOperativesPersistencePort notes) {
        return new TileImageService(briefings, reports, missions, notes);
    }

    /**
     * @param briefings the briefing use cases.
     * @param reports   the report use cases.
     * @param missions  the persistence of the missions.
     * @param profiles  the persistence of the user profiles, for the name of a commander.
     * @return the common list of the briefings and reports of an operative or a commander ({@code ActivityQuery}).
     */
    @Bean
    public ActivityService activityService(
            final BriefingQuery briefings, final ReportQuery reports, final MissionPersistencePort missions,
            final UserProfilePersistencePort profiles) {
        return new ActivityService(briefings, reports, missions, profiles);
    }

    /**
     * @param notes     the persistence of the notes to operatives.
     * @param briefings the persistence of the briefings.
     * @param missions  the persistence of the missions, for the names of the missions.
     * @param catalog   the known factions.
     * @param dcisClock the clock.
     * @return the public bulletin board of a faction ({@code BulletinBoardQuery}).
     */
    @Bean
    public BulletinBoardService bulletinBoardService(
            final NoteToOperativesPersistencePort notes,
            final BriefingPersistencePort briefings,
            final MissionPersistencePort missions,
            final CatalogReferencePort catalog,
            final Clock dcisClock) {
        return new BulletinBoardService(notes, briefings, missions, catalog, dcisClock);
    }
}
