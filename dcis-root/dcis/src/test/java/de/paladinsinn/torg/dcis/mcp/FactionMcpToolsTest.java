/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.api.dto.CosmDto;
import de.paladinsinn.torg.dcis.api.dto.FactionDetailDto;
import de.paladinsinn.torg.dcis.api.dto.FactionPageDto;
import de.paladinsinn.torg.dcis.api.dto.FactionSummaryDto;
import de.paladinsinn.torg.dcis.api.dto.FactionWriteDto;
import de.paladinsinn.torg.dcis.api.dto.FactionXpDto;
import de.paladinsinn.torg.dcis.api.dto.FactionXpWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.DecisionPointApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.FactionApiMapper;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.FactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageChange;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.support.Factions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The faction tools call the ports of the REST API with the caller of the request and map like the REST API.
 */
class FactionMcpToolsTest {
    private static final UUID ID = UUID.fromString("70000000-0000-4000-8000-000000000001");
    private static final String SLUG = "syn-faction";
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"), UUID.randomUUID());

    private final FactionQuery query = mock(FactionQuery.class);
    private final FactionCommand command = mock(FactionCommand.class);
    private final FactionImageCommand images = mock(FactionImageCommand.class);
    private final FactionXpQuery xp = mock(FactionXpQuery.class);
    private final FactionXpCommand xpCommand = mock(FactionXpCommand.class);
    private final FactionApiMapper mapper = mock(FactionApiMapper.class);
    private final DecisionPointApiMapper xpMapper = mock(DecisionPointApiMapper.class);
    private final DcisMcpSupport support = mock(DcisMcpSupport.class);
    private final MessageLocalizer t = mock(MessageLocalizer.class);
    private final Factions factions = mock(Factions.class);
    private final Faction faction = Faction.builder().id(ID).slug(SLUG).name("SYN Faction").build();

    private FactionMcpTools tools;

    @BeforeEach
    void setUp() {
        when(support.caller()).thenReturn(ORGA);
        when(support.getLocalizer()).thenReturn(t);
        when(support.getFactions()).thenReturn(factions);
        when(xp.balances()).thenReturn(Map.of(SLUG, FactionXp.empty(ID, SLUG).toBuilder().balance(7).build()));
        tools = new FactionMcpTools(query, command, images, xp, xpCommand, mapper, xpMapper, support);
    }

    private static FactionDetailDto detail(final String slug) {
        return new FactionDetailDto(ID, slug, "SYN Faction", null, null, null, null, null, null, null, null, null,
                null);
    }

    @Test
    void theListAddsTheBalancesAndZeroForAFactionWithoutAccount() {
        Page<Faction> page = new Page<>(List.of(faction), 0, 20, 2);
        when(query.list(new PageRequest(0, 20))).thenReturn(page);
        when(mapper.toPage(page, t)).thenReturn(new FactionPageDto(List.of(
                new FactionSummaryDto(SLUG, "SYN", "core-earth", null),
                new FactionSummaryDto("other", "Other", null, null)), 0, 20, 2, 1));

        FactionPageDto result = tools.factionsList(null, null);

        assertThat(result.content()).extracting(FactionSummaryDto::xp).containsExactly(7, 0);
        assertThat(result.totalPages()).isEqualTo(1);
    }

    @Test
    void aFactionIsFoundByIdOrSlugWithItsBalance() {
        when(query.findById(ID)).thenReturn(Optional.of(faction));
        when(query.findBySlug(SLUG)).thenReturn(Optional.of(faction));
        when(mapper.toDetail(faction, t, true)).thenReturn(detail(SLUG));

        assertThat(tools.factionGet(ID.toString()).xp()).isEqualTo(7);
        assertThat(tools.factionGet(SLUG).xp()).isEqualTo(7);
    }

    @Test
    void anUnknownFactionIsNotFound() {
        when(query.findBySlug("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tools.factionGet("missing")).isInstanceOf(FactionNotFoundException.class);
        assertThatThrownBy(() -> tools.factionGet(null)).isInstanceOf(FactionNotFoundException.class);
    }

    @Test
    void theCosmsAreLabelled() {
        when(factions.cosms()).thenReturn(List.of("core-earth"));
        when(factions.cosmLabel(t, "core-earth")).thenReturn("Core Earth");

        assertThat(tools.cosmsList()).containsExactly(new CosmDto("core-earth", "Core Earth"));
    }

    @Test
    void theBalanceOfAFactionIsMapped() {
        FactionXp account = FactionXp.empty(ID, SLUG);
        FactionXpDto dto = mock(FactionXpDto.class);
        when(xp.balance(SLUG)).thenReturn(account);
        when(xpMapper.toXp(account)).thenReturn(dto);

        assertThat(tools.factionXpGet(SLUG)).isSameAs(dto);
    }

    @Test
    void createUpdateAndDeleteUseTheCallerAndTheIdOrSlug() {
        FactionWriteDto body = new FactionWriteDto(SLUG, "Name", "Text", "core-earth", "System", "SYN entry");
        when(mapper.toFaction(body)).thenReturn(faction);
        when(command.create(faction, "SYN entry", ORGA)).thenReturn(faction);
        when(command.update(ID, "Name", "Text", "System", "SYN entry", ORGA)).thenReturn(faction);
        when(command.updateBySlug(SLUG, "Name", "Text", "System", "SYN entry", ORGA)).thenReturn(faction);
        when(mapper.toDetail(faction, t)).thenReturn(detail(SLUG));

        assertThat(tools.factionCreate(body).xp()).isEqualTo(7);
        assertThat(tools.factionUpdate(ID.toString(), body).slug()).isEqualTo(SLUG);
        assertThat(tools.factionUpdate(SLUG, body).slug()).isEqualTo(SLUG);
        assertThat(tools.factionDelete(ID.toString(), ID.toString())).isEqualTo(ID.toString());
        assertThat(tools.factionDelete(SLUG, SLUG)).isEqualTo(SLUG);

        verify(command).delete(ID, ORGA);
        verify(command).deleteBySlug(SLUG, ORGA);
    }

    @Test
    void theBalanceIsChangedAndNeedsAValue() {
        FactionXp account = FactionXp.empty(ID, SLUG);
        FactionXpDto dto = mock(FactionXpDto.class);
        when(xpCommand.change(SLUG, 5, 3, "SYN entry", ORGA)).thenReturn(account);
        when(xpMapper.toXp(account)).thenReturn(dto);

        assertThat(tools.factionXpChange(SLUG, new FactionXpWriteDto(5, 3, "SYN entry"))).isSameAs(dto);
        assertThatThrownBy(() -> tools.factionXpChange(SLUG, new FactionXpWriteDto(null, 3, null)))
                .isInstanceOf(InvalidDecisionPointException.class);
    }

    @Test
    void anImageIsAttachedImportedOrKeptWithItsText() {
        UUID image = UUID.randomUUID();
        when(images.changeImagesBySlug(eq(SLUG), any(), eq("SYN entry"), eq(ORGA))).thenReturn(faction);
        when(mapper.toDetail(faction, t, true)).thenReturn(detail(SLUG));

        tools.factionImageSet(SLUG, "logo", image, null, "Alt", "SYN entry");
        tools.factionImageSet(SLUG, "favicon", null, "https://images.example/a.png", "Alt", "SYN entry");
        assertThat(tools.factionImageSet(SLUG, "logo", null, null, "Alt", "SYN entry").slug()).isEqualTo(SLUG);

        verify(images).changeImagesBySlug(SLUG, List.of(FactionImageChange.attach(FactionImageKind.LOGO, image,
                "Alt")), "SYN entry", ORGA);
        verify(images).changeImagesBySlug(SLUG, List.of(FactionImageChange.importFrom(FactionImageKind.FAVICON,
                "https://images.example/a.png", "Alt")), "SYN entry", ORGA);
        verify(images).changeImagesBySlug(SLUG, List.of(FactionImageChange.keep(FactionImageKind.LOGO, "Alt")),
                "SYN entry", ORGA);
    }

    @Test
    void anImageNeedsAKnownKindAndOneSource() {
        assertThatThrownBy(() -> tools.factionImageSet(SLUG, "banner", null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> tools.factionImageSet(SLUG, "logo", UUID.randomUUID(), "https://x.example", null,
                null)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(images);
    }

    @Test
    void anImageIsRemoved() {
        when(images.changeImagesBySlug(SLUG, List.of(FactionImageChange.remove(FactionImageKind.LOGO)), null, ORGA))
                .thenReturn(faction);
        when(mapper.toDetail(faction, t, true)).thenReturn(detail(SLUG));

        assertThat(tools.factionImageRemove(SLUG, "logo", null).slug()).isEqualTo(SLUG);
    }
}
