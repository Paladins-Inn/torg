/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.application.port.in.EditorArticleView;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleAuthor;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.mcp.dto.EditorArticleMcpDto;
import de.paladinsinn.torg.cen.mcp.dto.EditorVariantMcpDto;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The mapper of the MCP tools gives an editor the variants with the AI flag, the switch of the label, the names of the
 * authors, and the copy of the DCIS object.
 */
class CenMcpMapperTest {
    private static final UUID ID = UUID.fromString("5e0e0000-0003-4000-8000-000000000001");
    private static final UUID SOURCE = UUID.fromString("5e0e0000-0003-4000-8000-000000000002");
    private static final UUID PROFILE = UUID.fromString("5e0e0000-0003-4000-8000-000000000003");
    private static final Instant NOW = Instant.parse("2026-12-31T10:00:00Z");

    private final CenMcpMapper mapper = new CenMcpMapperImpl();

    @Test
    void anArticleCarriesItsVariantsAuthorsAndSource() {
        Article article = Article.draft(ID, "synthetic-faction", new SourceRef(SourceKind.MISSION, SOURCE),
                        new ArticleVariant("en", "SYN Title", "SYN teaser", "SYN text", "", true), NOW)
                .withVariant(new ArticleVariant("de", "SYN Titel", "", ""), NOW)
                .withAuthor(PROFILE, "SYN Editor").withAiLabelHidden(true);
        SourceObject source = SourceObject.builder().ref(new SourceRef(SourceKind.MISSION, SOURCE)).version(1)
                .name("SYN Mission").summary("SYN summary").factions(Set.of("synthetic-faction"))
                .ced(LocalDate.of(2018, 3, 24)).build();
        EditorArticleView.TeamEntry member = new EditorArticleView.TeamEntry("SYN Hero", "https://dcis/op", "won",
                "SYN debrief", true);

        EditorArticleMcpDto dto = mapper.toArticle(new EditorArticleView(article, source, "https://dcis/m",
                List.of(member)));

        assertThat(dto.id()).isEqualTo(ID);
        assertThat(dto.sourceKind()).isEqualTo(SourceKind.MISSION);
        assertThat(dto.sourceId()).isEqualTo(SOURCE);
        assertThat(dto.aiLabelHidden()).isTrue();
        assertThat(dto.authors()).containsExactly("SYN Editor");
        assertThat(dto.variants()).containsExactly(
                new EditorVariantMcpDto("de", "SYN Titel", "", "", "", false, false),
                new EditorVariantMcpDto("en", "SYN Title", "SYN teaser", "SYN text", "", true, true));
        assertThat(dto.source().name()).isEqualTo("SYN Mission");
        assertThat(dto.source().kind()).isEqualTo(SourceKind.MISSION);
        assertThat(dto.source().id()).isEqualTo(SOURCE);
        assertThat(dto.dcisUrl()).isEqualTo("https://dcis/m");
        assertThat(dto.team()).containsExactly(member);
    }

    @Test
    void anArticleWithoutItsSourceHasNone() {
        Article article = Article.draft(ID, "synthetic-faction", new SourceRef(SourceKind.REPORT, SOURCE),
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW);

        assertThat(mapper.toArticle(new EditorArticleView(article, null, null)).source()).isNull();
        assertThat(mapper.toVariant(null)).isNull();
    }
}
