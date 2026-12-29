/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.CampaignCommand;
import de.paladinsinn.torg.dcis.application.port.in.CampaignNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.CampaignQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidCampaignException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CampaignPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.domain.event.CampaignEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.CampaignPolicy;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Reads and changes the one campaign (ADR-062). */
@Slf4j
@RequiredArgsConstructor
public class CampaignService implements CampaignQuery, CampaignCommand {
    /** The slug of the campaign. */
    @NonNull
    private final String slug;
    @NonNull
    private final CampaignPersistencePort persistence;
    @NonNull
    private final CatalogReferencePort catalog;
    @NonNull
    private final CampaignPolicy policy;
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

    @Override
    public Optional<Campaign> current() {
        return persistence.findBySlug(slug).filter(campaign -> !campaign.isDeleted());
    }

    @Override
    public LocalDate currentCed() {
        return current().map(Campaign::getCed).orElse(Campaign.START);
    }

    @Override
    public Campaign update(final Campaign changes, final String historyEntry, final OperativeCaller caller) {
        log.debug("Changing campaign. campaign={}, caller={}", slug, caller.logId());
        if (!caller.isPrivileged()) {
            log.info("Campaign change denied: the caller is neither orga nor admin. caller={}", caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        Campaign stored = current().orElseThrow(CampaignNotFoundException::new);
        Campaign toSave = stored.withDetailsOf(changes, clock);
        List<Violation> violations = new ArrayList<>(policy.violationsOf(toSave));
        unknown(violations, "heroFactions", toSave.getHeroFactions(), stored);
        unknown(violations, "villainFactions", toSave.getVillainFactions(), stored);
        violations.addAll(HistoryEntry.violationsOf("historyEntry", historyEntry));
        if (!violations.isEmpty()) {
            log.info("Campaign not saved: data is invalid. campaign={}, errors={}", slug, violations);
            throw new InvalidCampaignException(violations);
        }
        Campaign result = persistence.save(toSave);
        events.publish(new CampaignEvent(DcisChange.UPDATED, result, EventHistory.of(caller.profileId(), historyEntry,
                HistoryEntries.change(HistoryOwner.of(result), HistoryAction.MODIFIED))));
        log.info("Campaign changed. campaign={}, ced={}, caller={}", slug, result.getCed(), caller.logId());
        return result;
    }

    /** A new faction MUST exist and not be withdrawn; a faction that the campaign names already stays (ADR-043). */
    private void unknown(final List<Violation> violations, final String field, final Set<String> factions,
                         final Campaign stored) {
        factions.stream()
                .filter(faction -> !stored.names(faction))
                .filter(faction -> !catalog.isKnownFaction(faction) || catalog.isWithdrawnFaction(faction))
                .sorted()
                .forEach(faction -> violations.add(Violation.of(field, Violation.UNKNOWN_FACTION, faction)));
    }
}
