/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EntityBlockProcessorTest {

    private final ConditionalBlockProcessor conditionalProcessor = new ConditionalBlockProcessor();
    private final EntityReferenceProcessor entityProcessor = new EntityReferenceProcessor();
    private final RawHtmlProcessor rawHtmlProcessor = new RawHtmlProcessor();
    private final GameTokenProcessor gameTokenProcessor = new GameTokenProcessor();
    private final MarkdownProcessor markdownProcessor = new MarkdownProcessor();

    private EntityBlockProcessor processorFor(BlockContentResolver resolver) {
        return new EntityBlockProcessor(
                resolver, conditionalProcessor, entityProcessor, rawHtmlProcessor, gameTokenProcessor, markdownProcessor);
    }

    @Test
    void nullInput_returnsEmpty() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.empty());
        assertEquals("", processor.process(null, Set.of()));
    }

    @Test
    void emptyInput_returnsEmpty() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.empty());
        assertEquals("", processor.process("", Set.of()));
    }

    @Test
    void noTokens_textUnchanged() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.empty());
        assertEquals("plain text", processor.process("plain text", Set.of()));
    }

    @Test
    void accessibleEntryRendersFieldRowsAndTitleLink() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.of(
                BlockContentResolver.BlockContent.withFields("Ape", "/threats/ape", List.of(
                        new BlockContentResolver.Field("Toughness", "9", false),
                        new BlockContentResolver.Field("Wounds", "5", false)))));

        String result = processor.process("[BLOCK:threat:ape]", Set.of());

        assertTrue(result.contains("<table class=\"entity-block entity-block-threat\">"));
        assertTrue(result.contains("<a href=\"/threats/ape\">Ape</a>"));
        assertTrue(result.contains("<td>Toughness</td><td>9</td>"));
        assertTrue(result.contains("<td>Wounds</td><td>5</td>"));
    }

    @Test
    void accessibleEntryWithoutFieldsRendersProse() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.of(
                BlockContentResolver.BlockContent.withProse("Mask", "/items/mask", "A plain **description**.")));

        String result = processor.process("[BLOCK:item:mask]", Set.of());

        assertTrue(result.contains("<td colspan=\"2\">"));
        assertTrue(result.contains("<strong>description</strong>"));
    }

    @Test
    void accessibleEntryWithNeitherFieldsNorProseRendersAnEmptyCardWithoutCrashing() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.of(
                BlockContentResolver.BlockContent.withFields("Unparented", "/tags/unparented", List.of())));

        String result = processor.process("[BLOCK:tag:unparented]", Set.of());

        assertTrue(result.contains("<table class=\"entity-block entity-block-tag\">"));
        assertTrue(result.contains("<a href=\"/tags/unparented\">Unparented</a>"));
        assertTrue(result.contains("<tbody></tbody>"));
    }

    @Test
    void lockedEntryRendersTeaserWithoutLeakingContent() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.of(
                BlockContentResolver.BlockContent.locked("Secret Threat", "/threats/secret", List.of("Sourcebook Aysle"))));

        String result = processor.process("[BLOCK:threat:secret]", Set.of());

        assertTrue(result.contains("entity-block-locked"));
        assertTrue(result.contains("Requires: Sourcebook Aysle"));
        assertFalse(result.contains("Toughness"));
    }

    @Test
    void unknownAreaTag_rendersVisibleUnknownMarker() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.empty());
        String result = processor.process("[BLOCK:not-an-area:foo]", Set.of());
        assertTrue(result.contains("entity-block-unknown"));
        assertTrue(result.contains("Unknown not-an-area: foo"));
    }

    @Test
    void knownAreaUnresolvedSlug_rendersVisibleUnknownMarker() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.empty());
        String result = processor.process("[BLOCK:threat:ghost]", Set.of());
        assertTrue(result.contains("entity-block-unknown"));
        assertTrue(result.contains("Unknown threat: ghost"));
    }

    @Test
    void blockKeywordIsCaseInsensitive() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.of(
                BlockContentResolver.BlockContent.withProse("Ape", "/threats/ape", "text")));
        assertTrue(processor.process("[block:threat:ape]", Set.of()).contains("entity-block"));
        assertTrue(processor.process("[Block:threat:ape]", Set.of()).contains("entity-block"));
    }

    @Test
    void markupFieldValueRendersEntityReferencesAndGameTokens() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.of(
                BlockContentResolver.BlockContent.withFields("Ape", "/threats/ape", List.of(
                        new BlockContentResolver.Field("Perks", "see <perk:negation>, suffers [shock]", true)))));

        String result = processor.process("[BLOCK:threat:ape]", Set.of());

        assertTrue(result.contains("entity-ref entity-ref-perk"));
        assertTrue(result.contains("game-token-shock"));
    }

    @Test
    void markupFieldValueIsNotHtmlEscaped() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.of(
                BlockContentResolver.BlockContent.withFields("Ape", "/threats/ape", List.of(
                        new BlockContentResolver.Field("Notes", "**bold**", true)))));

        assertTrue(processor.process("[BLOCK:threat:ape]", Set.of()).contains("<strong>bold</strong>"));
    }

    @Test
    void plainFieldValueIsHtmlEscapedNotRenderedAsMarkup() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.of(
                BlockContentResolver.BlockContent.withFields("Ape", "/threats/ape", List.of(
                        new BlockContentResolver.Field("Notes", "<script>alert(1)</script>", false)))));

        String result = processor.process("[BLOCK:threat:ape]", Set.of());
        assertFalse(result.contains("<script>"));
        assertTrue(result.contains("&lt;script&gt;"));
    }

    @Test
    void proseValueHonoursConditionalBlocksWithOwnedProducts() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.of(
                BlockContentResolver.BlockContent.withProse("Ape", "/threats/ape",
                        "<IF:sourcebook-aysle>Aysle text</IF><IF:!sourcebook-aysle>Core text</IF>")));

        String owned = processor.process("[BLOCK:threat:ape]", Set.of("sourcebook-aysle"));
        assertTrue(owned.contains("Aysle text"));
        assertFalse(owned.contains("Core text"));

        String unowned = processor.process("[BLOCK:threat:ape]", Set.of());
        assertTrue(unowned.contains("Core text"));
        assertFalse(unowned.contains("Aysle text"));
    }

    @Test
    void nestedBlockTokenInsideAFieldValueIsNeverExpanded() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.of(
                BlockContentResolver.BlockContent.withFields("Ape", "/threats/ape", List.of(
                        new BlockContentResolver.Field("Notes", "[BLOCK:threat:ape]", true)))));

        String result = processor.process("[BLOCK:threat:ape]", Set.of());

        // The literal nested token text survives untouched: the sub-pipeline never runs EntityBlockProcessor.
        assertEquals(1, result.split("<table class=\"entity-block", -1).length - 1);
        assertTrue(result.contains("[BLOCK:threat:ape]"));
    }

    @Test
    void multipleTokensAreAllReplaced() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.of(
                BlockContentResolver.BlockContent.withProse(area + ":" + slug, "/" + area + "/" + slug, "x")));

        String result = processor.process("[BLOCK:threat:ape] and [BLOCK:item:mask]", Set.of());

        assertTrue(result.contains("entity-block-threat"));
        assertTrue(result.contains("entity-block-item"));
    }
}
