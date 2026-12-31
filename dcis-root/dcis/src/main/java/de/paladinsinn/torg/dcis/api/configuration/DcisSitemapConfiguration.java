/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.content.sitemap.RobotsRules;
import de.paladinsinn.torg.core.content.sitemap.SitemapEntry;
import de.paladinsinn.torg.core.content.sitemap.SitemapEntrySource;
import de.paladinsinn.torg.dcis.application.port.in.SitemapQuery;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.service.SitemapService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.util.List;

/**
 * The parts of the DCIS in the shared sitemap of {@code torg-content} (ADR-069): the public pages of an anonymous
 * visitor, and the rules of {@code /robots.txt}. The articles come from {@code torg-content}. No user profile, briefing,
 * debrief, report, or arbitration appears.
 */
@Configuration(proxyBeanMethods = false)
public class DcisSitemapConfiguration {
    /** The paths that crawlers skip: the REST API, the user profiles, the sign-in, and the actuator. */
    static final List<String> DISALLOWED = List.of("/api/", "/user-profile", "/oauth2/", "/login", "/logout",
            "/actuator/");

    /**
     * @param factions       the persistence of the factions.
     * @param operatives     the persistence of the operatives.
     * @param profiles       the persistence of the user profiles, for the state of the owners.
     * @param missions       the persistence of the missions.
     * @param decisionPoints the persistence of the decision points.
     * @param dcisClock      the clock.
     * @return the public pages of the sitemap ({@code SitemapQuery}).
     */
    @Bean
    public SitemapService sitemapService(final FactionPersistencePort factions,
                                         final OperativePersistencePort operatives,
                                         final UserProfilePersistencePort profiles,
                                         final MissionPersistencePort missions,
                                         final DecisionPointPersistencePort decisionPoints, final Clock dcisClock) {
        return new SitemapService(factions, operatives, profiles, missions, decisionPoints, dcisClock);
    }

    /**
     * @param query the public pages.
     * @return the source of the pages of the DCIS.
     */
    @Bean
    public SitemapEntrySource dcisSitemapSource(final SitemapQuery query) {
        return () -> query.publicPages().stream()
                .map(page -> SitemapEntry.of(page.path(),
                        page.lastModified() == null ? null : page.lastModified().toInstant()))
                .toList();
    }

    /**
     * @return the rules of {@code /robots.txt}.
     */
    @Bean
    public RobotsRules dcisRobotsRules() {
        return new RobotsRules(List.of("Delphi Council Information System - crawlers may index the public pages."),
                null, DISALLOWED);
    }
}
