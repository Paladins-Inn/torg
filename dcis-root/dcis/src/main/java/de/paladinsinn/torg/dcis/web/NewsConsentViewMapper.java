/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentDeclaration;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentEvidence;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.NewsConsentEvidenceRow;
import de.paladinsinn.torg.dcis.web.model.NewsConsentEvidenceView;
import de.paladinsinn.torg.dcis.web.model.NewsConsentFormView;
import de.paladinsinn.torg.dcis.web.model.NewsConsentSection;
import de.paladinsinn.torg.dcis.web.model.NewsConsentWithdrawalView;
import de.paladinsinn.torg.dcis.web.model.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Builds the views of the consent to the naming of an operative in Core Earth News (ADR-041).
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Component
@RequiredArgsConstructor
public class NewsConsentViewMapper {
    /** The path of the consent below the path of the operative. */
    static final String CONSENT = "/news-consent";
    /** The path of the withdrawal below the path of the operative. */
    static final String WITHDRAWAL_PATH = CONSENT + "/withdrawal";

    private final NewsConsentQuery query;
    private final MessageLocalizer t;

    /**
     * @param frame     the layout data.
     * @param operative the operative.
     * @param caller    the viewer.
     * @return the section of the detail page; {@code null} if the viewer may not see the consent.
     */
    public NewsConsentSection section(final Frame frame, final Operative operative, final OperativeCaller caller) {
        if (!OperativeVisibility.canSeeNewsConsent(operative, caller)) {
            return null;
        }
        String base = frame.operativeUrl(operative.getId());
        boolean granted = operative.hasNewsConsent();
        boolean present = granted && present().version().equals(operative.getNewsConsent().declaration());
        return new NewsConsentSection(granted,
                granted ? t.date(operative.getNewsConsent().since()) : null,
                granted ? operative.getNewsConsent().declaration() : null,
                !present && !operative.isFrozen() && OperativeVisibility.canGrantNewsConsent(operative, caller)
                        ? base + CONSENT : null,
                granted && OperativeVisibility.canWithdrawNewsConsent(operative, caller) ? base + WITHDRAWAL_PATH : null,
                OperativeVisibility.canSeeNewsConsentEvidence(caller)
                        ? frame.url(Frame.NEWS_CONSENT_EVIDENCE) + "?operative=" + operative.getId() : null);
    }

    private NewsConsentDeclaration present() {
        return query.presentDeclaration(t.locale().getLanguage());
    }

    /**
     * @param frame     the layout data.
     * @param operative the operative.
     * @param errors    the localized errors.
     * @return the form with the present declaration in the language of the user.
     */
    public NewsConsentFormView form(final Frame frame, final Operative operative, final List<String> errors) {
        String base = frame.operativeUrl(operative.getId());
        return new NewsConsentFormView(frame, operative.getId().toString(), operative.getName(), base + CONSENT, base,
                present(), operative.hasNewsConsent(), errors);
    }

    /**
     * @param frame     the layout data.
     * @param operative the operative.
     * @param caller    the user.
     * @param errors    the localized errors.
     * @return the page that asks for the confirmation of the withdrawal.
     */
    public NewsConsentWithdrawalView withdrawal(final Frame frame, final Operative operative,
                                                final OperativeCaller caller, final List<String> errors) {
        String base = frame.operativeUrl(operative.getId());
        return new NewsConsentWithdrawalView(frame, operative.getId().toString(), operative.getName(),
                base + WITHDRAWAL_PATH, base, !caller.owns(operative.getOwner()), errors);
    }

    /**
     * @param frame     the layout data.
     * @param operative the id of the operative of the search, as entered.
     * @param profile   the id of the user profile of the search, as entered.
     * @param errors    the localized errors of the search.
     * @param found     the evidences.
     * @return the admin page.
     */
    public NewsConsentEvidenceView evidence(final Frame frame, final String operative, final String profile,
                                            final List<String> errors, final Page<NewsConsentEvidence> found) {
        String url = frame.url(Frame.NEWS_CONSENT_EVIDENCE) + "?operative="
                + URLEncoder.encode(operative, StandardCharsets.UTF_8) + "&profile="
                + URLEncoder.encode(profile, StandardCharsets.UTF_8) + "&page=";
        return new NewsConsentEvidenceView(frame, operative, profile, errors, url + (found.page() + 1),
                found.content().stream().map(evidence -> row(frame, evidence)).toList(),
                Paging.of(found, number -> url + number));
    }

    private NewsConsentEvidenceRow row(final Frame frame, final NewsConsentEvidence evidence) {
        return new NewsConsentEvidenceRow(evidence.getId().toString(), frame.operativeUrl(evidence.getOperative()),
                evidence.getOperative().toString(),
                evidence.getProfileDeleted() == null
                        ? frame.url(Frame.USER_PROFILES) + "?text=" + evidence.getProfile() : null,
                evidence.getProfile().toString(), evidence.getHandlerName(), evidence.getHandlerEmail(),
                t.date(evidence.getGranted()), dateOrNull(evidence.getEnded()), evidence.getDeclaration(),
                evidence.getLanguage(), t.languageName(Locale.forLanguageTag(evidence.getLanguage())),
                query.declaration(evidence.getDeclaration(), evidence.getLanguage())
                        .map(NewsConsentDeclaration::paragraphs).orElse(List.of()),
                dateOrNull(evidence.getDeleteAfter()), dateOrNull(evidence.getHeldSince()),
                frame.url(Frame.NEWS_CONSENT_EVIDENCE) + "/" + evidence.getId() + "/hold");
    }

    private String dateOrNull(final OffsetDateTime value) {
        return value == null ? null : t.date(value);
    }
}
