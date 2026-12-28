/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.LegalEntryNotWrittenException;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentCommand;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentDeclarationChangedException;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentGrant;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativePseudonymizedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.NewsConsentDeclarationPort;
import de.paladinsinn.torg.dcis.application.port.out.NewsConsentEvidencePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentChange;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentDeclaration;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentEvidence;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The consent of the handler to the naming of an operative in articles of Core Earth News (ADR-041). Only the owner
 * consents, and only with the present declaration. The owner withdraws the consent, and an admin on request of the
 * owner. The use case stores the mark of the operative and the new evidence; the event of the operative carries the
 * legal entry (ADR-053), and its listeners end the former evidence and plan the repetitions ({@link
 * NewsConsentRecorder}).
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class NewsConsentService implements NewsConsentCommand, NewsConsentQuery {
    /** The language of the declaration if there is no text in the language of the user. */
    private static final String DEFAULT_LANGUAGE = "en";

    @NonNull
    private final OperativePersistencePort operatives;
    /** The name and the email address of the handler for the evidence. */
    @NonNull
    private final UserProfilePersistencePort profiles;
    @NonNull
    private final NewsConsentEvidencePersistencePort evidences;
    @NonNull
    private final NewsConsentDeclarationPort declarations;
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

    @Override
    public NewsConsentDeclaration presentDeclaration(final String language) {
        String version = declarations.presentVersion();
        return declarations.find(version, language).or(() -> declarations.find(version, DEFAULT_LANGUAGE))
                .orElseThrow(() -> new IllegalStateException("No English text of the declaration " + version));
    }

    @Override
    public Optional<NewsConsentDeclaration> declaration(final String version, final String language) {
        return declarations.find(version, language);
    }

    @Override
    public void grant(final String faction, final UUID id, final NewsConsentGrant grant, final OperativeCaller caller) {
        log.debug("Granting the news consent. faction={}, operative={}, caller={}", faction, id, caller.logId());
        Operative stored = require(faction, id);
        if (!OperativeVisibility.canGrantNewsConsent(stored, caller)) {
            throw denied("News consent not granted: the caller is not the handler.", id, caller);
        }
        if (stored.isFrozen()) {
            log.info("News consent not granted: pseudonymized and retired. operative={}", id);
            throw new OperativePseudonymizedException(stored.getFaction(), id);
        }
        String version = declarations.presentVersion();
        check(grant, version, id);
        if (stored.hasNewsConsent() && version.equals(stored.getNewsConsent().declaration())) {
            log.debug("News consent exists already. operative={}", id);
            return;
        }
        // The closing of the account ends the consents, so it must not run between this check and the commit.
        if (!evidences.lockOpenProfile(stored.getOwner())) {
            throw denied("News consent not granted: the account of the handler is not open.", id, caller);
        }
        UserProfile handler = profiles.findById(stored.getOwner()).orElseThrow(
                () -> denied("News consent not granted: the handler has no user profile.", id, caller));
        Operative changed = stored.grantNewsConsent(version, clock);
        Operative result = operatives.save(changed);
        addEvidence(changed, handler, grant.language(), stored.hasNewsConsent());
        events.publish(NewsConsentHistory.event(result,
                stored.hasNewsConsent() ? NewsConsentChange.RENEWED : NewsConsentChange.GRANTED, version,
                caller.profileId()));
        log.info("News consent granted. operative={}, caller={}, declaration={}", id, caller.logId(), version);
    }

    private void check(final NewsConsentGrant grant, final String presentVersion, final UUID id) {
        List<Violation> violations = new ArrayList<>();
        if (!grant.confirmed()) {
            violations.add(Violation.of("newsConsentConfirmed", Violation.UNCONFIRMED));
        }
        boolean named = grant.declaration() != null && !grant.declaration().isBlank();
        if (!named) {
            violations.add(Violation.of("newsConsentDeclaration", Violation.REQUIRED));
        }
        if (grant.language() == null || declarations.find(presentVersion, grant.language()).isEmpty()) {
            violations.add(Violation.of("newsConsentLanguage", Violation.LANGUAGE));
        }
        if (!violations.isEmpty()) {
            log.info("News consent not granted: data is invalid. operative={}, errors={}", id, violations);
            throw InvalidOperativeException.of(violations);
        }
        if (!presentVersion.equals(grant.declaration())) {
            log.info("News consent not granted: the declaration has changed. operative={}", id);
            throw new NewsConsentDeclarationChangedException(id, presentVersion);
        }
    }

    private void addEvidence(final Operative operative, final UserProfile handler, final String language,
                             final boolean renewal) {
        try {
            if (renewal) {
                evidences.end(operative.getId(), operative.getNewsConsent().since());
            }
            evidences.add(NewsConsentEvidence.builder()
                    .operative(operative.getId())
                    .profile(handler.getId())
                    .granted(operative.getNewsConsent().since())
                    .declaration(operative.getNewsConsent().declaration())
                    .language(language)
                    .handlerName(handler.getName() == null ? handler.getUserName() : handler.getName())
                    .handlerEmail(handler.getEmail())
                    .build());
        } catch (RuntimeException failure) {
            throw new LegalEntryNotWrittenException(HistoryOwnerType.OPERATIVE, operative.getId(), failure);
        }
    }

    @Override
    public void withdraw(
            final String faction, final UUID id, final boolean requestedByHandler, final OperativeCaller caller) {
        log.debug("Withdrawing the news consent. faction={}, operative={}, caller={}", faction, id, caller.logId());
        Operative stored = require(faction, id);
        if (!OperativeVisibility.canWithdrawNewsConsent(stored, caller)) {
            throw denied("News consent not withdrawn: the caller is neither the handler nor an admin.", id, caller);
        }
        boolean handler = caller.owns(stored.getOwner());
        if (!handler && !requestedByHandler) {
            log.info("News consent not withdrawn: no request of the handler. operative={}, caller={}", id,
                    caller.logId());
            throw InvalidOperativeException.of(
                    List.of(Violation.of("newsConsentRequested", Violation.UNCONFIRMED)));
        }
        if (!stored.hasNewsConsent()) {
            log.debug("No news consent to withdraw. operative={}", id);
            return;
        }
        end(stored, handler ? NewsConsentChange.WITHDRAWN : NewsConsentChange.WITHDRAWN_ON_REQUEST, caller.profileId());
        log.info("News consent withdrawn. operative={}, caller={}", id, caller.logId());
    }

    @Override
    public int endForClosedAccount(final UUID profile, final UUID actor) {
        List<Operative> consented = operatives.findByOwner(profile).stream().filter(Operative::hasNewsConsent).toList();
        consented.forEach(operative -> end(operative, NewsConsentChange.ENDED_BY_CLOSING, actor));
        log.info("News consents of a closed account ended. profile={}, operatives={}", profile, consented.size());
        return consented.size();
    }

    private void end(final Operative stored, final NewsConsentChange reason, final UUID actor) {
        Operative result = operatives.save(stored.endNewsConsent(clock));
        events.publish(NewsConsentHistory.event(result, reason, stored.getNewsConsent().declaration(), actor));
    }

    private Operative require(final String faction, final UUID id) {
        return operatives.findById(id).filter(operative -> operative.getFaction().equals(faction)).orElseThrow(() -> {
            log.info("Operative not found. faction={}, operative={}", faction, id);
            return new OperativeNotFoundException(faction, id);
        });
    }

    private static OperativeAccessDeniedException denied(
            final String reason, final UUID id, final OperativeCaller caller) {
        log.info("{} operative={}, caller={}", reason, id, caller.logId());
        return new OperativeAccessDeniedException(caller.logId(), id);
    }
}
