/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.core.persistence.history.web.HistoryRow;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The owner of an operative and the creator of a history entry as the pages show them (ADR-041, ADR-053, ADR-056):
 * the name of the user profile, the organisation for an operative without owner, a dash for an unknown name, and
 * nothing for a reader who may not see the owner.
 */
class DcisViewMapperOwnerTest {
    private static final UUID OWNER = UUID.fromString("90000000-0000-4000-8000-000000000001");
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 1, 10, 30, 0, 0, ZoneOffset.UTC);
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"));
    private static final OperativeCaller OWNER_CALLER = new OperativeCaller("test-player-a", Set.of("HANDLER"),
            OWNER);
    private static final OperativeCaller NAMESAKE = new OperativeCaller("test-player-a", Set.of("HANDLER"),
            UUID.fromString("90000000-0000-4000-8000-000000000002"));

    private final MessageLocalizer t = TestLocalizer.create();
    private DcisViewMapper mapper;
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        CatalogReferencePort catalog = mock(CatalogReferencePort.class);
        when(catalog.factions()).thenReturn(List.of("delphi-council"));
        when(catalog.cosms()).thenReturn(List.of("core-earth"));
        mapper = new DcisViewMapper(t, new Factions(catalog, "delphi-council"), mock(FactionQuery.class),
                mock(HistoryQuery.class));
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, false,
                "test-player-a", null, "/ctx/operative", List.of());
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static Operative.OperativeBuilder operative() {
        return Operative.builder().id(UUID.fromString("00000000-0000-4000-8000-000000000001"))
                .faction("delphi-council").name("Jane-Doe").cosm("core-earth").created(NOW).modified(NOW)
                .owner(OWNER).ownerName("Test Player A");
    }

    @Test
    void theOwnerAndPrivilegedReadersSeeTheNameOfTheProfile() {
        assertThat(mapper.detail(frame, operative().build(), OWNER_CALLER).owner()).isEqualTo("Test Player A");
        assertThat(mapper.detail(frame, operative().build(), ORGA).owner()).isEqualTo("Test Player A");
        assertThat(mapper.form(frame, operative().build(), null, OWNER_CALLER, List.of()).owner())
                .isEqualTo("Test Player A");
    }

    @Test
    void otherReadersSeeNoOwnerEvenWithTheUserNameOfTheOwner() {
        assertThat(mapper.detail(frame, operative().build(), NAMESAKE).owner()).isNull();
        assertThat(mapper.detail(frame, operative().build(), OperativeCaller.anonymous()).owner()).isNull();
    }

    @Test
    void anOperativeWithoutOwnerBelongsToTheOrganisation() {
        Operative pseudonymized = operative().owner(null).ownerName(null).build();

        assertThat(mapper.detail(frame, pseudonymized, ORGA).owner()).isEqualTo(t.text("operative.organisation"))
                .isEqualTo("Organisation");
        assertThat(mapper.form(frame, pseudonymized, null, ORGA, List.of()).owner()).isEqualTo("Organisation");
        // Nobody owns it, so a handler does not see it as owner.
        assertThat(mapper.detail(frame, pseudonymized, OWNER_CALLER).owner()).isNull();
    }

    @Test
    void anOwnerWithoutKnownNameShowsADash() {
        Operative unnamed = operative().ownerName(null).build();

        assertThat(mapper.detail(frame, unnamed, ORGA).owner()).isEqualTo(t.text("operative.none")).isEqualTo("—");
        assertThat(mapper.form(frame, unnamed, null, OWNER_CALLER, List.of()).owner()).isEqualTo("—");
        assertThat(mapper.form(frame, null, null, OWNER_CALLER, List.of()).owner()).isNull();
    }

    @Test
    void theFormCarriesTheErrorOfTheNameField() {
        assertThat(mapper.form(frame, null, null, OWNER_CALLER, List.of("e"), "Name: taken").nameError())
                .isEqualTo("Name: taken");
        assertThat(mapper.form(frame, null, null, OWNER_CALLER, List.of()).nameError()).isNull();
    }

    @Test
    void theHistoryShowsTheNameOfTheCreatorProfileOrADash() {
        HistoryEntry named = HistoryEntry.builder().ownerType(HistoryOwnerType.OPERATIVE).ownerId(OWNER)
                .creator(OWNER).creatorName("Test Player A").data("named").created(NOW).build();
        HistoryEntry organisation = HistoryEntry.builder().ownerType(HistoryOwnerType.OPERATIVE).ownerId(OWNER)
                .data("organisation").created(NOW).build();
        HistoryEntry hidden = HistoryEntry.builder().ownerType(HistoryOwnerType.OPERATIVE).ownerId(OWNER)
                .creator(OWNER).data("hidden").created(NOW).build();

        List<HistoryRow> rows = mapper.history(new MockHttpServletRequest(), "/ctx/operative/x/history", ORGA, null,
                false, new Page<>(List.of(named, organisation, hidden), 0, 20, 3), Set.of(), null, List.of()).rows();

        assertThat(rows).extracting(HistoryRow::author).containsExactly("Test Player A", null, null);
    }
}
