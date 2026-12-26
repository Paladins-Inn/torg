/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.mapper.FactionApiMapperImpl;
import de.paladinsinn.torg.dcis.api.security.SharedProfileAuthorities;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.FactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionInUseException;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.FactionSlugTakenException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The faction resource takes a UUID or a slug on the same path (ADR-043). Two methods per verb are told apart by the
 * regular expressions of their path variables alone: a UUID, also one that begins with {@code a} to {@code f}, reaches
 * the id method, a slug reaches the slug method, and no value reaches both. A value that matched both methods would
 * fail with "Ambiguous handler methods" instead of an answer. The controller runs with mocked use cases in a standalone
 * {@link MockMvc}, which uses the {@code PathPatternParser} of the application.
 */
class FactionApiPathBindingTest {
    private static final String BASE = "/api/faction";
    private static final String MEDIA_TYPE = OperativeApiController.MEDIA_TYPE;
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-21T10:00:00Z");
    private static final String BODY = "{\"slug\":\"changed-slug\",\"name\":\"Synthetic Name\","
            + "\"description\":\"Synthetic description\",\"cosm\":\"aysle\",\"systemName\":\"Synthetic System\",\"historyEntry\":\"Synthetic entry\"}";

    private final FactionQuery query = mock(FactionQuery.class);
    private final FactionCommand command = mock(FactionCommand.class);
    private final TestingAuthenticationToken orga = new TestingAuthenticationToken("orga-member", null, "ROLE_ORGA");

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        FactionApiController controller = new FactionApiController(query, command, new FactionApiMapperImpl(),
                new OperativeCallerFactory(SharedProfileAuthorities::profileIdOf), TestLocalizer.create());
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new ApiExceptionHandler(TestLocalizer.create()))
                .build();
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static Faction faction(final UUID id, final String slug) {
        return Faction.builder().id(id).slug(slug).name("Synthetic Name").description("Synthetic description")
                .created(NOW).modified(NOW).build();
    }

    /** UUIDs from a seeded generator (deterministic) and one for every leading hexadecimal digit. */
    private static List<UUID> uuids() {
        Random random = new Random(33132L);
        List<UUID> result = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            result.add(new UUID(random.nextLong(), random.nextLong()));
        }
        for (char first : "0123456789abcdef".toCharArray()) {
            result.add(UUID.fromString(first + "3f1c2d4-5e6f-4a7b-8c9d-0e1f2a3b4c5d"));
        }
        assertThat(result).extracting(uuid -> uuid.toString().charAt(0))
                .contains('a', 'b', 'c', 'd', 'e', 'f');
        return result;
    }

    @Test
    void everyUuidReachesTheIdMethods() throws Exception {
        for (UUID id : uuids()) {
            when(query.findById(id)).thenReturn(Optional.of(faction(id, "synthetic-faction")));
            when(command.update(eq(id), anyString(), anyString(), anyString(), anyString(), any()))
                    .thenReturn(faction(id, "synthetic-faction"));

            mvc.perform(get(BASE + "/" + id).accept(MEDIA_TYPE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(id.toString()));
            mvc.perform(put(BASE + "/" + id).principal(orga).contentType(MEDIA_TYPE).content(BODY))
                    .andExpect(status().isOk());
            mvc.perform(delete(BASE + "/" + id).principal(orga))
                    .andExpect(status().isNoContent());

            verify(query).findById(id);
            verify(command).update(eq(id), eq("Synthetic Name"), eq("Synthetic description"),
                    eq("Synthetic System"), eq("Synthetic entry"),
                    eq(new OperativeCaller("orga-member", Set.of("ORGA"))));
            verify(command).delete(id, new OperativeCaller("orga-member", Set.of("ORGA")));
        }
        verify(query, never()).findBySlug(anyString());
        verify(command, never()).updateBySlug(anyString(), anyString(), anyString(), anyString(), anyString(), any());
        verify(command, never()).deleteBySlug(anyString(), any());
    }

    @Test
    void everySlugReachesTheSlugMethods() throws Exception {
        List<String> slugs = List.of("delphi-council", "a1", "a" + "b".repeat(62),
                // One character more or less than a UUID, and a UUID shape with a letter that is no hex digit.
                "a3f1c2d4-5e6f-4a7b-8c9d-0e1f2a3b4c5dx", "a3f1c2d4-5e6f-4a7b-8c9d-0e1f2a3b4c5",
                "g3f1c2d4-5e6f-4a7b-8c9d-0e1f2a3b4c5d");
        for (String slug : slugs) {
            when(query.findBySlug(slug)).thenReturn(Optional.of(faction(UUID.randomUUID(), slug)));
            when(command.updateBySlug(eq(slug), anyString(), anyString(), anyString(), anyString(), any()))
                    .thenReturn(faction(UUID.randomUUID(), slug));

            mvc.perform(get(BASE + "/" + slug).accept(MEDIA_TYPE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.slug").value(slug));
            // The slug of the body never replaces the slug of the path.
            mvc.perform(put(BASE + "/" + slug).principal(orga).contentType(MEDIA_TYPE).content(BODY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.slug").value(slug));
            mvc.perform(delete(BASE + "/" + slug).principal(orga))
                    .andExpect(status().isNoContent());

            verify(query).findBySlug(slug);
            verify(command).updateBySlug(eq(slug), eq("Synthetic Name"), eq("Synthetic description"),
                    eq("Synthetic System"), eq("Synthetic entry"), any());
            verify(command).deleteBySlug(eq(slug), any());
        }
        verify(query, never()).findById(any());
        verify(command, never()).update(any(), anyString(), anyString(), anyString(), anyString(), any());
        verify(command, never()).delete(any(), any());
    }

    @Test
    void valuesThatAreNeitherUuidNorSlugReachNoMethod() throws Exception {
        for (String value : List.of("A3F1C2D4-5E6F-4A7B-8C9D-0E1F2A3B4C5D", "A-b", "1abc", "-x", "x",
                "a" + "b".repeat(63))) {
            mvc.perform(get(BASE + "/" + value)).andExpect(status().isNotFound());
            mvc.perform(put(BASE + "/" + value).principal(orga).contentType(MEDIA_TYPE).content(BODY))
                    .andExpect(status().isNotFound());
            mvc.perform(delete(BASE + "/" + value).principal(orga)).andExpect(status().isNotFound());
        }
        verifyNoInteractions(query, command);
    }

    @Test
    void theReservedSlugReachesNoMethod() throws Exception {
        // "new" is reserved (FactionSlug.RESERVED): it is never a slug, so the path answers 404 and never reaches a
        // method, while a slug that only contains it is an ordinary slug.
        mvc.perform(get(BASE + "/new")).andExpect(status().isNotFound());
        mvc.perform(put(BASE + "/new").principal(orga).contentType(MEDIA_TYPE).content(BODY))
                .andExpect(status().isNotFound());
        mvc.perform(delete(BASE + "/new").principal(orga)).andExpect(status().isNotFound());
        verifyNoInteractions(query, command);

        when(query.findBySlug("news")).thenReturn(Optional.of(faction(UUID.randomUUID(), "news")));
        mvc.perform(get(BASE + "/news").accept(MEDIA_TYPE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("news"));
    }

    @Test
    void creatingTheReservedSlugIsABadRequest() throws Exception {
        when(command.create(any(), isNull(), any())).thenThrow(InvalidFactionException.of(List.of(
                Violation.of("slug", Violation.RESERVED, "new"))));

        mvc.perform(post(BASE).principal(orga).contentType(MEDIA_TYPE).content("{\"slug\":\"new\",\"name\":\"N\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.violations[0].field").value("slug"))
                .andExpect(jsonPath("$.violations[0].code").value(Violation.RESERVED))
                .andExpect(jsonPath("$.violations[0].message").value("Slug must not be new, because new is reserved."));
    }

    @Test
    void theListIsPagedAndLocalized() throws Exception {
        Faction seed = faction(UUID.randomUUID(), "delphi-council");
        Faction other = faction(UUID.randomUUID(), "other-faction");
        when(query.list(new PageRequest(0, 100))).thenReturn(new Page<>(List.of(seed, other), 0, 100, 2));

        mvc.perform(get(BASE).queryParam("size", "1000").accept(MEDIA_TYPE).header("Accept-Language", "de"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].slug").value("delphi-council"))
                .andExpect(jsonPath("$.content[0].name").value("Delphi-Rat"))
                .andExpect(jsonPath("$.content[1].name").value("Synthetic Name"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(1));
        mvc.perform(get(BASE).queryParam("page", "-1")).andExpect(status().isBadRequest());
    }

    @Test
    void creationAnswersWithTheLocationOfTheSlug() throws Exception {
        UUID id = UUID.randomUUID();
        ArgumentCaptor<Faction> submitted = ArgumentCaptor.forClass(Faction.class);
        when(command.create(submitted.capture(), eq("Synthetic entry"), any())).thenReturn(faction(id, "new-faction"));

        mvc.perform(post(BASE).principal(orga).contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                        .content(BODY.replace("changed-slug", "new-faction")))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "http://localhost/api/faction/new-faction"))
                .andExpect(jsonPath("$.id").value(id.toString()));

        assertThat(submitted.getValue().getSlug()).isEqualTo("new-faction");
        assertThat(submitted.getValue().getName()).isEqualTo("Synthetic Name");
        assertThat(submitted.getValue().getDescription()).isEqualTo("Synthetic description");
    }

    @Test
    void unknownFactionsAreNotFound() throws Exception {
        UUID id = UUID.randomUUID();
        when(query.findById(id)).thenReturn(Optional.empty());
        when(query.findBySlug("gone-faction")).thenReturn(Optional.empty());
        when(command.update(eq(id), anyString(), anyString(), anyString(), anyString(), any()))
                .thenThrow(new FactionNotFoundException(id));

        mvc.perform(get(BASE + "/" + id)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Not found"));
        mvc.perform(get(BASE + "/gone-faction")).andExpect(status().isNotFound());
        mvc.perform(put(BASE + "/" + id).principal(orga).contentType(MEDIA_TYPE).content(BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void ruleViolationsConflictsAndDenialsAreProblemDetails() throws Exception {
        when(command.create(any(), isNull(), any())).thenThrow(InvalidFactionException.of(List.of(
                Violation.of("slug", Violation.PATTERN, "[a-z]"))));
        mvc.perform(post(BASE).principal(orga).contentType(MEDIA_TYPE).content("{\"slug\":\"A-b\",\"name\":\"N\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.title").value("Invalid faction"))
                .andExpect(jsonPath("$.violations[0].field").value("slug"))
                .andExpect(jsonPath("$.violations[0].code").value(Violation.PATTERN));

        doThrow(new FactionSlugTakenException("delphi-council")).when(command).create(any(), eq("taken"), any());
        mvc.perform(post(BASE).principal(orga).contentType(MEDIA_TYPE)
                        .content("{\"slug\":\"delphi-council\",\"name\":\"N\",\"historyEntry\":\"taken\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Slug taken"));

        doThrow(new FactionInUseException("busy-faction", 2)).when(command).deleteBySlug(eq("busy-faction"), any());
        mvc.perform(delete(BASE + "/busy-faction").principal(orga))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Faction in use"));

        doThrow(new OperativeAccessDeniedException("player-member", null)).when(command)
                .deleteBySlug(eq("other-faction"), any());
        mvc.perform(delete(BASE + "/other-faction")).andExpect(status().isForbidden());
    }
}
