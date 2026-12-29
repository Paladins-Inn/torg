/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.security.autoconfigure.RoleScopeSource;
import de.paladinsinn.torg.core.security.web.RoleScopeNames;
import de.paladinsinn.torg.dcis.application.port.in.CampaignQuery;
import de.paladinsinn.torg.dcis.application.port.out.CampaignObjectsPort;
import de.paladinsinn.torg.dcis.application.port.out.CampaignPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.service.CampaignRepeatService;
import de.paladinsinn.torg.dcis.application.service.CampaignService;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaCampaignObjectsAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaCampaignPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.mapper.BriefingEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.CampaignEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.DebriefEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.DecisionPointEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.MissionEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.NoteToOperativesEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.ReportEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.BriefingRepository;
import de.paladinsinn.torg.dcis.data.repository.CampaignRepository;
import de.paladinsinn.torg.dcis.data.repository.DebriefRepository;
import de.paladinsinn.torg.dcis.data.repository.DecisionPointRepository;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.CampaignPolicy;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.util.Map;

/**
 * Wires the campaign (ADR-062) and the role groups of the campaigns (ADR-056). The roles {@code orga/<campaign-slug>} and
 * {@code judge/<campaign-slug>} exist and grant nothing yet: no rule of the DCIS asks for their authorities.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CampaignProperties.class)
public class CampaignObjectConfiguration {
    /** The families of the role groups that take the slug of a campaign as their scope. */
    static final String ORGA = "orga";
    static final String JUDGE = "judge";

    @Bean
    JpaCampaignPersistenceAdapter campaignPersistenceAdapter(final CampaignRepository repository,
                                                             final CampaignEntityMapper mapper) {
        return new JpaCampaignPersistenceAdapter(repository, mapper);
    }

    @Bean
    CampaignService campaignService(final CampaignProperties properties, final CampaignPersistencePort persistence,
                                    final CatalogReferencePort catalog, final DcisEventPort events,
                                    final Clock dcisClock) {
        return new CampaignService(properties.current(), persistence, catalog, new CampaignPolicy(), events, dcisClock);
    }

    /** The closed list of the campaigns: only a group with the slug of a campaign gives a role. */
    @Bean
    RoleScopeSource campaignRoleScopes(final CampaignProperties properties) {
        return () -> Map.of(ORGA, properties.slugs(), JUDGE, properties.slugs());
    }

    /** Registered as bean so its {@code @Transactional} methods are proxied. */
    @Bean
    JpaCampaignObjectsAdapter campaignObjectsAdapter(
            final MissionRepository missions, final MissionEntityMapper missionsMapper,
            final BriefingRepository briefings, final BriefingEntityMapper briefingsMapper,
            final DebriefRepository debriefs, final DebriefEntityMapper debriefsMapper,
            final NoteToOperativesRepository notes, final NoteToOperativesEntityMapper notesMapper,
            final ReportRepository reports, final ReportEntityMapper reportsMapper,
            final DecisionPointRepository decisionPoints, final DecisionPointEntityMapper decisionPointsMapper) {
        return new JpaCampaignObjectsAdapter(missions, missionsMapper,
                briefings, briefingsMapper,
                debriefs, debriefsMapper,
                notes, notesMapper,
                reports, reportsMapper,
                decisionPoints, decisionPointsMapper);
    }

    @Bean
    CampaignRepeatService campaignRepeatService(final CampaignQuery campaigns, final CampaignObjectsPort objects,
                                                final DcisEventPort events) {
        return new CampaignRepeatService(campaigns, objects, events);
    }

    /** The profile pages show the name of the campaign instead of its slug. */
    @Bean
    RoleScopeNames campaignRoleScopeNames(final CampaignQuery campaigns) {
        return (family, scope, locale) -> campaigns.current().filter(campaign -> campaign.getSlug().equals(scope))
                .map(Campaign::getName);
    }
}
