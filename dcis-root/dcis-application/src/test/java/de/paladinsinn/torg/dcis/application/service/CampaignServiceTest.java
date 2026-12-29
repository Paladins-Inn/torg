/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.CampaignNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidCampaignException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CampaignPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.event.CampaignEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.DcisEvent;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.CampaignPolicy;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The use cases of the campaign (ADR-062). All data is synthetic. */
class CampaignServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-29T10:00:00Z"), ZoneOffset.UTC);
    private static final UUID PROFILE = new UUID(9, 9);
    private static final OperativeCaller ORGA = new OperativeCaller("syn-orga", Set.of("ORGA"), PROFILE);
    private static final Campaign STORED = Campaign.builder().id(new UUID(1, 1)).version(3).slug("syn-campaign")
            .name("SYN Campaign").ced(LocalDate.of(2018, 3, 1)).heroFaction("syn-hero").heroFaction("syn-gone").build();

    private final CampaignPersistencePort persistence = mock(CampaignPersistencePort.class);
    private final CatalogReferencePort catalog = new CatalogReferencePort() {
        @Override
        public List<String> factions() {
            return List.of("syn-hero", "syn-villain", "syn-withdrawn");
        }

        @Override
        public List<String> withdrawnFactions() {
            return List.of("syn-withdrawn");
        }

        @Override
        public List<String> cosms() {
            return List.of();
        }
    };
    private final List<DcisEvent> events = new ArrayList<>();
    private final CampaignService service = new CampaignService("syn-campaign", persistence, catalog, new CampaignPolicy(),
            events::add, CLOCK);

    @BeforeEach
    void setUp() {
        when(persistence.findBySlug("syn-campaign")).thenReturn(Optional.of(STORED));
        when(persistence.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void theCedIsTheOneOfTheCampaignAndTheStartOfTheWarsWithoutOne() {
        assertThat(service.current()).contains(STORED);
        assertThat(service.currentCed()).isEqualTo("2018-03-01");

        when(persistence.findBySlug("syn-campaign")).thenReturn(Optional.empty());
        assertThat(service.currentCed()).isEqualTo("2017-04-02");
        when(persistence.findBySlug("syn-campaign")).thenReturn(Optional.of(STORED.toBuilder()
                .deleted(OffsetDateTime.now(CLOCK)).build()));
        assertThat(service.current()).isEmpty();
    }

    @Test
    void aChangeWritesTheHistoryAndAnEvent() {
        // syn-gone is no faction any more; the campaign keeps it, on whatever side
        Campaign changed = service.update(STORED.toBuilder().name("SYN New").clearHeroFactions().heroFaction("syn-hero")
                .villainFaction("syn-villain").villainFaction("syn-gone").build(), "SYN reason", ORGA);

        assertThat(changed.getName()).isEqualTo("SYN New");
        assertThat(events).singleElement().isInstanceOfSatisfying(CampaignEvent.class, event -> {
            assertThat(event.change()).isEqualTo(DcisChange.UPDATED);
            assertThat(event.campaign()).isSameAs(changed);
            assertThat(event.history().actor()).isEqualTo(PROFILE);
            assertThat(event.history().text()).isEqualTo("SYN reason");
            assertThat(event.history().entries()).singleElement().satisfies(entry -> {
                assertThat(entry.ownerType()).isEqualTo(HistoryOwnerType.CAMPAIGN);
                assertThat(entry.ownerId()).isEqualTo(STORED.getId());
            });
        });
        assertThat(service.update(STORED.toBuilder().version(null).build(), null, ORGA)).isEqualTo(STORED);
    }

    @Test
    void invalidDataAndUnknownOrWithdrawnFactionsAreRefused() {
        Campaign invalid = STORED.toBuilder().name(" ").heroFaction("syn-withdrawn").villainFaction("syn-nobody").build();

        assertThatThrownBy(() -> service.update(invalid, "x".repeat(5001), ORGA))
                .isInstanceOfSatisfying(InvalidCampaignException.class, refused -> assertThat(refused.violationCodes())
                        .extracting(Violation::field).containsExactly("name", "heroFactions", "villainFactions",
                                "historyEntry"));
        assertThat(events).isEmpty();
    }

    @Test
    void theVersionOfTheChangeHasNoEffect() {
        Campaign other = STORED.toBuilder().version(2).build();

        assertThat(service.update(other, null, ORGA).getVersion()).isEqualTo(STORED.getVersion());
    }

    @Test
    void onlyOrgaAndAdminChangeTheCampaignAndTheRolesOfACampaignGrantNothing() {
        for (Set<String> roles : List.of(Set.of("JUDGE", "HANDLER", "COMMANDER"),
                Set.of("ORGA_delphi-council", "JUDGE_delphi-council"), Set.<String>of())) {
            assertThatThrownBy(() -> service.update(STORED, null, new OperativeCaller("syn", roles, PROFILE)))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        assertThat(service.update(STORED, null, new OperativeCaller("syn", Set.of("ADMIN"), PROFILE))).isNotNull();
    }

    @Test
    void withoutACampaignNothingCanBeChanged() {
        when(persistence.findBySlug("syn-campaign")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(STORED, null, ORGA)).isInstanceOf(CampaignNotFoundException.class);
    }
}
