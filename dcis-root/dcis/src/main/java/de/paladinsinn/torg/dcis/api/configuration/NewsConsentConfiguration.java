/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.security.application.service.FieldEncryption;
import de.paladinsinn.torg.dcis.api.newsconsent.ClasspathNewsConsentDeclarations;
import de.paladinsinn.torg.dcis.api.newsconsent.NewsConsentEventListener;
import de.paladinsinn.torg.dcis.api.newsconsent.NewsConsentJob;
import de.paladinsinn.torg.dcis.api.newsconsent.NewsConsentProperties;
import de.paladinsinn.torg.dcis.api.newsconsent.NewsConsentPurgeHook;
import de.paladinsinn.torg.dcis.api.newsconsent.NewsConsentSchedule;
import de.paladinsinn.torg.dcis.api.newsconsent.SharedFieldCipher;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentCommand;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceCommand;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentRepeatCommand;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.FieldCipherPort;
import de.paladinsinn.torg.dcis.application.port.out.NewsConsentDeclarationPort;
import de.paladinsinn.torg.dcis.application.port.out.NewsConsentEvidencePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.NewsConsentRepeatPort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.service.NewsConsentEvidenceService;
import de.paladinsinn.torg.dcis.application.service.NewsConsentRecorder;
import de.paladinsinn.torg.dcis.application.service.NewsConsentRepeatService;
import de.paladinsinn.torg.dcis.application.service.NewsConsentService;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaNewsConsentEvidenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaNewsConsentRepeatAdapter;
import de.paladinsinn.torg.dcis.data.mapper.NewsConsentEvidenceEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.NewsConsentEvidenceRepository;
import de.paladinsinn.torg.dcis.data.repository.NewsConsentRepeatRepository;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentRepetition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.scheduling.support.PeriodicTrigger;

import java.time.Clock;
import java.time.ZoneOffset;

/**
 * Wires the consent of the handler to the naming of an operative in Core Earth News (ADR-041, ADR-065): the use cases,
 * the persistence of the evidences and of the planned repetitions, the listener of the domain events, the purge hook,
 * and the two jobs ({@code dcis.news-consent.*}).
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(NewsConsentProperties.class)
public class NewsConsentConfiguration {
    /**
     * @param encryption the field encryption of {@code torg-security}.
     * @return the encryption of the contact data in the evidences.
     */
    @Bean
    public FieldCipherPort fieldCipherPort(final FieldEncryption encryption) {
        return new SharedFieldCipher(encryption);
    }

    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @return the persistence adapter of the evidences.
     */
    @Bean
    public JpaNewsConsentEvidenceAdapter newsConsentEvidenceAdapter(
            final NewsConsentEvidenceRepository repository, final NewsConsentEvidenceEntityMapper mapper) {
        return new JpaNewsConsentEvidenceAdapter(repository, mapper);
    }

    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @return the persistence adapter of the planned repetitions.
     */
    @Bean
    public JpaNewsConsentRepeatAdapter newsConsentRepeatAdapter(final NewsConsentRepeatRepository repository) {
        return new JpaNewsConsentRepeatAdapter(repository);
    }

    /**
     * @return the texts of the declaration.
     */
    @Bean
    public NewsConsentDeclarationPort newsConsentDeclarationPort() {
        return new ClasspathNewsConsentDeclarations();
    }

    /**
     * @param properties the settings.
     * @return how often the event of a changed consent is sent again.
     */
    @Bean
    public NewsConsentRepetition newsConsentRepetition(final NewsConsentProperties properties) {
        return new NewsConsentRepetition(properties.getRepeat().getInterval(), properties.getRepeat().getDuration());
    }

    /**
     * @param operatives   the persistence of the operatives.
     * @param profiles     the persistence of the user profiles, for the evidence.
     * @param evidences    the persistence of the evidences.
     * @param declarations the texts of the declaration.
     * @param events       the publisher of the domain events; its listeners write the legal history.
     * @param dcisClock    the clock.
     * @return the use cases of the consent ({@code NewsConsentCommand}, {@code NewsConsentQuery}).
     */
    @Bean
    public NewsConsentService newsConsentService(
            final OperativePersistencePort operatives, final UserProfilePersistencePort profiles,
            final NewsConsentEvidencePersistencePort evidences, final NewsConsentDeclarationPort declarations,
            final DcisEventPort events, final Clock dcisClock) {
        return new NewsConsentService(operatives, profiles, evidences, declarations, events, dcisClock);
    }

    /**
     * @param evidences the persistence of the evidences.
     * @param events    the publisher of the domain events.
     * @param dcisClock the clock.
     * @return the use cases of the evidences ({@code NewsConsentEvidenceQuery}, {@code NewsConsentEvidenceCommand}).
     */
    @Bean
    public NewsConsentEvidenceService newsConsentEvidenceService(
            final NewsConsentEvidencePersistencePort evidences, final DcisEventPort events, final Clock dcisClock) {
        return new NewsConsentEvidenceService(evidences, events, dcisClock);
    }

    /**
     * @param repeats    the planned repetitions.
     * @param operatives the persistence of the operatives.
     * @param repetition how often the event is sent again.
     * @param events     the publisher of the domain events.
     * @param dcisClock  the clock.
     * @return the use case that sends the events again ({@code NewsConsentRepeatCommand}).
     */
    @Bean
    public NewsConsentRepeatService newsConsentRepeatService(
            final NewsConsentRepeatPort repeats, final OperativePersistencePort operatives,
            final NewsConsentRepetition repetition, final DcisEventPort events, final Clock dcisClock) {
        return new NewsConsentRepeatService(repeats, operatives, repetition, events, dcisClock);
    }

    /**
     * @param evidences  the persistence of the evidences.
     * @param repeats    the planned repetitions.
     * @param repetition how often the event is sent again.
     * @param dcisClock  the clock.
     * @param consents   the use cases of the consent.
     * @return the synchronous listener of the changes of operatives and of the closing of accounts.
     */
    @Bean
    public NewsConsentEventListener newsConsentEventListener(
            final NewsConsentEvidencePersistencePort evidences, final NewsConsentRepeatPort repeats,
            final NewsConsentRepetition repetition, final Clock dcisClock, final NewsConsentCommand consents) {
        return new NewsConsentEventListener(new NewsConsentRecorder(evidences, repeats, repetition, dcisClock),
                consents);
    }

    /**
     * @param evidences the use cases of the evidences.
     * @return the purge hook that starts the retention of the evidences of a deleted user profile.
     */
    @Bean
    public NewsConsentPurgeHook newsConsentPurgeHook(final NewsConsentEvidenceCommand evidences) {
        return new NewsConsentPurgeHook(evidences);
    }

    /**
     * @param evidences the use cases of the evidences.
     * @return one run of the deletion of the evidences whose retention is over.
     */
    @Bean
    public NewsConsentJob newsConsentEvidenceDeletionJob(final NewsConsentEvidenceCommand evidences) {
        return new NewsConsentJob("evidence-deletion", evidences::findDue, evidences::deleteDue);
    }

    /**
     * @param repeats the use case that sends the events again.
     * @return one run of the repetitions.
     */
    @Bean
    public NewsConsentJob newsConsentRepeatJob(final NewsConsentRepeatCommand repeats) {
        return new NewsConsentJob("repeat", repeats::findDue, repeats::repeat);
    }

    /**
     * Off with {@code dcis.news-consent.evidence-deletion.enabled=false}.
     *
     * @param newsConsentEvidenceDeletionJob the job.
     * @param properties                     the schedule.
     * @return the running schedule; the context closes it at shutdown.
     */
    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(prefix = "dcis.news-consent.evidence-deletion", name = "enabled", havingValue = "true",
            matchIfMissing = true)
    public NewsConsentSchedule newsConsentEvidenceDeletionSchedule(
            final NewsConsentJob newsConsentEvidenceDeletionJob, final NewsConsentProperties properties) {
        return new NewsConsentSchedule(newsConsentEvidenceDeletionJob,
                new CronTrigger(properties.getEvidenceDeletion().getCron(), ZoneOffset.UTC), "evidence-deletion");
    }

    /**
     * Off with {@code dcis.news-consent.repeat.enabled=false}.
     *
     * @param newsConsentRepeatJob the job.
     * @param properties           the schedule.
     * @return the running schedule; the context closes it at shutdown.
     */
    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(prefix = "dcis.news-consent.repeat", name = "enabled", havingValue = "true",
            matchIfMissing = true)
    public NewsConsentSchedule newsConsentRepeatSchedule(
            final NewsConsentJob newsConsentRepeatJob, final NewsConsentProperties properties) {
        PeriodicTrigger trigger = new PeriodicTrigger(properties.getRepeat().getCheck());
        trigger.setInitialDelay(properties.getRepeat().getCheck());
        return new NewsConsentSchedule(newsConsentRepeatJob, trigger, "repeat");
    }
}
