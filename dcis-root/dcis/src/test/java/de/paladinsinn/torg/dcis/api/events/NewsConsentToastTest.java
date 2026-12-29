/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events;

import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.dcis.domain.event.CampaignObjectsRepeated;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentChange;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentHoldChanged;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentRepetitionPlanned;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The toasts about the consent to the naming in Core Earth News and about an assignment (ADR-024, ADR-041). */
class NewsConsentToastTest {
    private static final UUID ACTOR = UUID.fromString("0a000000-0000-4000-8000-00000000000a");
    private final List<Object> published = new ArrayList<>();
    private final ActionToastListener listener = new ActionToastListener(published::add);

    @BeforeEach
    void signIn() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("user", "x",
                List.of(new UserProfileAuthority(ACTOR))));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    private static OperativeEvent event(final NewsConsentChange change, final OperativeEvent.OwnerChange owners) {
        EventHistoryEntry legal = EventHistoryEntry.of(HistoryOwnerType.OPERATIVE, ACTOR, HistoryType.PRIVATE,
                "history.news-consent.x", false).asLegal();
        return new OperativeEvent(DcisChange.UPDATED, Operative.builder().id(ACTOR).build(),
                change == null ? EventHistory.of(ACTOR, null) : EventHistory.of(ACTOR, null, legal), owners, change);
    }

    @Test
    void eachActionHasItsToastAndAConsequenceHasNone() {
        assertThat(ActionToastListener.code(event(NewsConsentChange.GRANTED, null))).contains("news-consent-granted");
        assertThat(ActionToastListener.code(event(NewsConsentChange.RENEWED, null))).contains("news-consent-renewed");
        assertThat(ActionToastListener.code(event(NewsConsentChange.WITHDRAWN, null)))
                .contains("news-consent-withdrawn");
        assertThat(ActionToastListener.code(event(NewsConsentChange.WITHDRAWN_ON_REQUEST, null)))
                .contains("news-consent-withdrawn");
        assertThat(ActionToastListener.code(event(NewsConsentChange.ENDED_BY_CLOSING, null))).isEmpty();
        assertThat(ActionToastListener.code(event(null, null))).as("a repetition").isEmpty();
    }

    @Test
    void anAssignmentHasItsToastWithAndWithoutAConsent() {
        OperativeEvent.OwnerChange owners = new OperativeEvent.OwnerChange(null, ACTOR);
        assertThat(ActionToastListener.code(event(null, owners))).contains("operative-owner-assigned");
        assertThat(ActionToastListener.code(event(NewsConsentChange.ENDED_BY_ASSIGNMENT, owners)))
                .contains("operative-owner-assigned");
    }

    @Test
    void theRepetitionOfAllConsentsHasAToastForTheAdminWhoStartedIt() {
        listener.on(new NewsConsentRepetitionPlanned(3, UUID.randomUUID()));
        assertThat(published).isEmpty();
        listener.on(new NewsConsentRepetitionPlanned(3, ACTOR));
        assertThat(published).hasSize(1);
        assertThat(published.toString()).contains("news-consent-repetition-planned");
    }

    @Test
    void theHoldOfAnEvidenceHasAToastForTheAdminWhoChangedIt() {
        listener.on(new NewsConsentHoldChanged(UUID.randomUUID(), true, ACTOR));
        listener.on(new NewsConsentHoldChanged(UUID.randomUUID(), false, ACTOR));
        listener.on(new NewsConsentHoldChanged(UUID.randomUUID(), false, UUID.randomUUID()));
        assertThat(published).hasSize(2);
        assertThat(published.toString()).contains("news-consent-evidence-held", "news-consent-evidence-released");
    }

    @Test
    void theRepetitionOfTheCampaignObjectsHasAToastForTheAdminWhoStartedIt() {
        listener.on(new CampaignObjectsRepeated(3, UUID.randomUUID()));
        assertThat(published).isEmpty();
        listener.on(new CampaignObjectsRepeated(3, ACTOR));
        assertThat(published.toString()).contains("campaign-repeated");
    }
}
