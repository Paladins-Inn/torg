/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.api.dto.OperativeDetailDto;
import de.paladinsinn.torg.dcis.api.dto.OperativePageDto;
import de.paladinsinn.torg.dcis.api.dto.OperativeSummaryDto;
import de.paladinsinn.torg.dcis.api.dto.OperativeWriteDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OperativeApiMapperTest {
    /** The synthetic user profile that owns the operative. */
    private static final UUID OWNER = UUID.fromString("90000000-0000-4000-8000-000000000001");
    private final OperativeApiMapper mapper = new OperativeApiMapperImpl();
    private final MessageLocalizer t = TestLocalizer.create();
    private final OffsetDateTime now = OffsetDateTime.parse("2026-12-14T10:00:00Z");

    private Operative operative;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.GERMAN);
        operative = Operative.builder()
                .id(UUID.randomUUID()).created(now).modified(now)
                .faction("delphi-council").owner(OWNER).ownerName("Test Player A").name("Jane-Doe")
                .cosm("core-earth").occupation("Realm Runner").portraitUrl("/images/" + UUID.randomUUID())
                .xp(60).money(999).description("Experienced").notes("secret")
                .build();
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private ApiContext as(final OperativeCaller caller) {
        return new ApiContext(t, caller, "/operatives");
    }

    @Test
    void theSummaryIsLocalizedAndPrefixesUploadedPortraits() {
        OperativeSummaryDto dto = mapper.toSummary(operative, as(OperativeCaller.anonymous()));

        assertThat(dto.id()).isEqualTo(operative.getId());
        assertThat(dto.cosm().slug()).isEqualTo("core-earth");
        assertThat(dto.cosm().name()).isEqualTo("Kernerde");
        assertThat(dto.clearance().level()).isEqualTo("beta");
        assertThat(dto.clearance().symbol()).isEqualTo("β");
        assertThat(dto.xp()).isEqualTo(60);
        assertThat(dto.retired()).isFalse();
        assertThat(dto.portraitUrl()).startsWith("/operatives/images/");
        assertThat(mapper.toSummary(null, as(OperativeCaller.anonymous()))).isNull();
    }

    @Test
    void theDetailHidesOwnerAndNotesFromAnonymousVisitors() {
        OperativeDetailDto dto = mapper.toDetail(operative, as(OperativeCaller.anonymous()));

        assertThat(dto.owner()).isNull();
        assertThat(dto.ownerName()).isNull();
        assertThat(dto.notes()).isNull();
        assertThat(dto.description()).isEqualTo("Experienced");
        assertThat(dto.hired()).isEqualTo(now);
        assertThat(dto.modified()).isEqualTo(now);
        assertThat(dto.retiredAt()).isNull();
        assertThat(mapper.toDetail(null, as(OperativeCaller.anonymous()))).isNull();
    }

    @Test
    void theOwnerSeesTheOwnerButNotTheNotes() {
        OperativeDetailDto dto = mapper.toDetail(operative,
                as(new OperativeCaller("test-player-a", Set.of("PLAYER"), OWNER)));

        assertThat(dto.owner()).isEqualTo(OWNER);
        assertThat(dto.ownerName()).isEqualTo("Test Player A");
        assertThat(dto.notes()).isNull();
    }

    @Test
    void anotherPlayerWithTheUserNameOfTheOwnerSeesNoOwner() {
        // The profile id decides the ownership, never the user name (ADR-056).
        OperativeDetailDto other = mapper.toDetail(operative, as(new OperativeCaller("test-player-a",
                Set.of("PLAYER"), UUID.fromString("90000000-0000-4000-8000-000000000002"))));
        OperativeDetailDto withoutProfile = mapper.toDetail(operative,
                as(new OperativeCaller("test-player-a", Set.of("PLAYER"))));

        assertThat(other.owner()).isNull();
        assertThat(other.ownerName()).isNull();
        assertThat(withoutProfile.owner()).isNull();
        assertThat(withoutProfile.ownerName()).isNull();
    }

    @Test
    void privilegedUsersSeeOwnerAndNotes() {
        Operative retired = operative.retire(java.time.Clock.fixed(now.toInstant(), java.time.ZoneOffset.UTC));
        OperativeDetailDto dto = mapper.toDetail(retired, as(new OperativeCaller("orga", Set.of("ORGA"))));

        assertThat(dto.owner()).isEqualTo(OWNER);
        assertThat(dto.ownerName()).isEqualTo("Test Player A");
        assertThat(dto.notes()).isEqualTo("secret");
        assertThat(dto.retired()).isTrue();
        assertThat(dto.retiredAt()).isEqualTo(now);
    }

    @Test
    void externalPortraitsStayUntouched() {
        Operative external = operative.toBuilder().portraitUrl("https://example.org/a.png").build();

        assertThat(mapper.toSummary(external, as(OperativeCaller.anonymous())).portraitUrl())
                .isEqualTo("https://example.org/a.png");
    }

    @Test
    void aPageIsMapped() {
        OperativePageDto dto = mapper.toPage(new Page<>(List.of(operative), 1, 10, 11),
                as(OperativeCaller.anonymous()));

        assertThat(dto.content()).hasSize(1);
        assertThat(dto.page()).isEqualTo(1);
        assertThat(dto.size()).isEqualTo(10);
        assertThat(dto.totalElements()).isEqualTo(11);
        assertThat(dto.totalPages()).isEqualTo(2);
        assertThat(mapper.toPage(null, as(OperativeCaller.anonymous()))).isNull();
    }

    @Test
    void aPageWithoutContentListIsMappedToNothing() {
        OperativePageDto dto = mapper.toPage(new Page<>(null, 0, 10, 0), as(OperativeCaller.anonymous()));

        assertThat(dto.content()).isEmpty();
    }

    @Test
    void writableFieldsReplaceTheOnesOfTheOperative() {
        Operative changed = mapper.apply(new OperativeWriteDto("New-Name", "tharkold", "Pilot",
                "/operatives/images/abc", "Text", 200L, "n", null), operative, "/operatives");

        assertThat(changed.getName()).isEqualTo("New-Name");
        assertThat(changed.getCosm()).isEqualTo("tharkold");
        assertThat(changed.getOccupation()).isEqualTo("Pilot");
        assertThat(changed.getPortraitUrl()).isEqualTo("/images/abc");
        assertThat(changed.getDescription()).isEqualTo("Text");
        assertThat(changed.getXp()).isEqualTo(200);
        assertThat(changed.getNotes()).isEqualTo("n");
        assertThat(changed.getMoney()).isEqualTo(999);
    }

    @Test
    void absentCosmXpAndNotesKeepTheirValue() {
        Operative changed = mapper.apply(new OperativeWriteDto("New-Name", null, null, null, null, null, null, null),
                operative, "");

        assertThat(changed.getCosm()).isEqualTo("core-earth");
        assertThat(changed.getXp()).isEqualTo(60);
        assertThat(changed.getNotes()).isEqualTo("secret");
        assertThat(changed.getOccupation()).isNull();
        assertThat(changed.getPortraitUrl()).isNull();
    }
}
