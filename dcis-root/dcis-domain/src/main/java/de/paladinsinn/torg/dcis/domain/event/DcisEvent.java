/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

/**
 * A domain event of the DCIS (ADR-060). The listeners run synchronously in the transaction of the use case that
 * published the event, so the event and the change commit or fail together.
 *
 * @author klenkes74
 * @since 2.2.0
 */
public sealed interface DcisEvent permits ArbitrationCreated, ArbitrationJudgeNeeded, ArbitrationJudgeAssigned,
        ArbitrationWithoutJudge, JudgeRoleLost, HistoryEntryAdded, NewsConsentHoldChanged,
        NewsConsentRepetitionPlanned, CampaignObjectsRepeated,
        HistoryEvent {
}
