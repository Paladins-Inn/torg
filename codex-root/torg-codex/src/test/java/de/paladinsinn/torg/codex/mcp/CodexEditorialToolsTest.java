/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import de.paladinsinn.torg.codex.api.admin.EditorialApiDtos;
import de.paladinsinn.torg.codex.api.admin.EditorialApiMapper;
import de.paladinsinn.torg.codex.api.admin.EditorialAuthors;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The editorial MCP tools with a mocked editorial catalog: they parse the changes like the editorial admin API, keep
 * its defaults, and show the authors that the editor may see.
 */
class CodexEditorialToolsTest {
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-00000000ed17");
    private static final EditorialCatalog.Summary SUMMARY = new EditorialCatalog.Summary("spells", ID, "Fireball");
    private static final EditorialCatalog.Record RECORD = new EditorialCatalog.Record(SUMMARY,
            Map.of("name", "Fireball"));
    private final EditorialCatalog catalog = mock(EditorialCatalog.class);
    private final EditorialHistoryQuery history = mock(EditorialHistoryQuery.class);
    private final EditorialAuthors authors = mock(EditorialAuthors.class);
    private final EditorialApiMapper mapper = new de.paladinsinn.torg.codex.api.admin.EditorialApiMapperImpl();
    private final CodexEditorialTools tools = new CodexEditorialTools(catalog, history, mapper, authors);

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void searchFieldsInitialValuesAndReadUseTheDefaultsOfTheAdminApi() {
        when(catalog.search("spells", null, 0, EditorialCatalog.DEFAULT_PAGE_SIZE))
                .thenReturn(new EditorialCatalog.Page(List.of(SUMMARY), null));
        when(catalog.search("spells", "fire", 5, 10)).thenReturn(new EditorialCatalog.Page(List.of(), 15));
        when(catalog.fields("spells", null)).thenReturn(List.of());
        when(catalog.initialValues("spells")).thenReturn(Map.of("name", ""));
        when(catalog.read("spells", ID)).thenReturn(RECORD);

        assertThat(tools.editorialSearch("spells", null, null, null).items()).hasSize(1);
        assertThat(tools.editorialSearch("spells", "fire", 5, 10).nextOffset()).isEqualTo(15);
        assertThat(tools.editorialFields("spells", null)).isEmpty();
        assertThat(tools.editorialInitialValues("spells")).containsEntry("name", "");
        assertThat(tools.editorialRead("spells", ID).values()).containsEntry("name", "Fireball");
    }

    @Test
    void choicesNeedAKnownPurpose() {
        when(catalog.choices(eq("spells"), any())).thenReturn(new EditorialCatalog.Page(List.of(), null));

        assertThat(tools.editorialChoices("spells", "drm-marker", ID, "text", "x", null, null).items()).isEmpty();
        ArgumentCaptor<EditorialCatalog.ChoiceQuery> query =
                ArgumentCaptor.forClass(EditorialCatalog.ChoiceQuery.class);
        verify(catalog).choices(eq("spells"), query.capture());
        assertThat(query.getValue()).isEqualTo(new EditorialCatalog.ChoiceQuery(EditorialCatalog.Purpose.DRM_MARKER,
                ID, "text", "x", 0, EditorialCatalog.DEFAULT_PAGE_SIZE));
        tools.editorialChoices("spells", "assignment", null, null, null, 3, 4);
        assertThatThrownBy(() -> tools.editorialChoices("spells", "unknown", null, null, null, null, null))
                .isInstanceOfSatisfying(EditorialCatalogException.class,
                        failure -> assertThat(failure.reason()).isEqualTo(EditorialCatalogException.Reason.INVALID));
    }

    @Test
    void validationParsesTheDraftWithoutSaving() {
        assertThat(tools.editorialValidate("spells", ID, Map.of("name", "x"), null).valid()).isTrue();
        assertThat(tools.editorialValidate("spells", null, null, Map.of("tags", Map.of("add", List.of())))
                .valid()).isTrue();

        verify(catalog).validate(eq("spells"), eq(ID), any());
        verify(catalog).validate(eq("spells"), isNull(), any());
    }

    @Test
    void createUpdateAndDeleteChangeTheRecord() {
        when(catalog.create(eq("spells"), any())).thenReturn(RECORD);
        when(catalog.update(eq("spells"), eq(ID), any())).thenReturn(RECORD);

        assertThat(tools.editorialCreate("spells", Map.of("name", "Fireball"), null).record().id()).isEqualTo(ID);
        assertThat(tools.editorialUpdate("spells", ID, null, null).record().name()).isEqualTo("Fireball");
        assertThat(tools.editorialDelete("factions", ID, ID.toString()))
                .isEqualTo(new CodexMcpResults.Done(ID.toString(), "deleted"));

        ArgumentCaptor<EditorialCatalog.Change> change = ArgumentCaptor.forClass(EditorialCatalog.Change.class);
        verify(catalog).create(eq("spells"), change.capture());
        assertThat(change.getValue().values()).containsEntry("name", "Fireball");
        verify(catalog).delete("factions", ID);
    }

    @Test
    void revisionsShowOnlyVisibleAuthors() {
        UUID visible = UUID.randomUUID();
        UUID hidden = UUID.randomUUID();
        UserProfile author = mock(UserProfile.class);
        when(author.getId()).thenReturn(visible);
        var editor = new TestingAuthenticationToken("editor", "", "ROLE_CHIEF_EDITOR");
        SecurityContextHolder.getContext().setAuthentication(editor);
        when(authors.find(visible, editor)).thenReturn(Optional.of(author));
        when(authors.find(hidden, editor)).thenReturn(Optional.empty());
        Instant created = Instant.parse("2026-12-31T10:00:00Z");
        when(history.revisions("spells", ID, 0, CodexEditorialTools.DEFAULT_REVISIONS)).thenReturn(
                new EditorialHistoryQuery.Revisions(List.of(
                        new EditorialHistoryQuery.Revision(2, created, visible, EditorialHistoryQuery.Kind.CHANGED,
                                true),
                        new EditorialHistoryQuery.Revision(1, created, hidden, EditorialHistoryQuery.Kind.CREATED,
                                false)), 2));
        when(history.revisions("spells", ID, 1, 1)).thenReturn(new EditorialHistoryQuery.Revisions(List.of(), 3));
        when(history.changes("spells", ID, 2)).thenReturn(new EditorialHistoryQuery.Changes(2,
                EditorialHistoryQuery.Kind.CHANGED, true, List.of()));

        EditorialApiDtos.RevisionPage page = tools.editorialRevisions("spells", ID, null, null);

        assertThat(page.content()).extracting(EditorialApiDtos.Revision::author).containsExactly(visible, null);
        assertThat(page.totalPages()).isEqualTo(1);
        assertThat(tools.editorialRevisions("spells", ID, 1, 1).totalPages()).isEqualTo(3);
        assertThat(tools.editorialChanges("spells", ID, 2).kind()).isEqualTo("changed");
        assertThat(Set.of(page.page(), page.size())).containsExactlyInAnyOrder(0, 20);
    }
}
