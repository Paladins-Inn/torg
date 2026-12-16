/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.card;

import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.ResolvedEntry;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.LinkedEntryRef;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.RequiredProductRef;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Embed;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Field;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Footer;
import de.paladinsinn.torg.codex.domain.access.EntryAccess;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogCategoryDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.*;
import de.paladinsinn.torg.codex.domain.markup.*;
import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DiscordCardMapperTest {

    private static final String BASE = "https://codex.example";
    private static final String GATED =
            "<IF:sourcebook-aysle>OWNER-ONLY</IF><IF:!sourcebook-aysle>TEASER-TEXT</IF>";

    private final TorgMarkupService markupService = markupService();
    private CurrentUserCensorFactory censorFactory;
    private DiscordCardMapper mapper;

    record TestEntry(UUID id, String name, Set<String> cosms, Set<String> products, ClearanceLevel level)
            implements ProductBoundEntry {
        TestEntry(final String name) {
            this(UUID.randomUUID(), name, Set.of(), Set.of(), null);
        }

        @Override
        public Set<String> products() {
            return products;
        }

        @Override
        public EntityType entityType() {
            return EntityType.SPELL;
        }

        @Override
        public ClearanceLevel clearanceLevel() {
            return level;
        }

        @Override
        public Set<String> cosmSlugs() {
            return cosms;
        }
    }

    private static TorgMarkupService markupService() {
        ConditionalBlockProcessor conditional = new ConditionalBlockProcessor();
        EntityReferenceProcessor entities = new EntityReferenceProcessor();
        RawHtmlProcessor rawHtml = new RawHtmlProcessor();
        GameTokenProcessor tokens = new GameTokenProcessor();
        MarkdownProcessor markdown = new MarkdownProcessor();
        return new TorgMarkupService(conditional, entities, rawHtml,
                new EntityBlockProcessor((area, slug) -> Optional.empty(), conditional, entities, rawHtml, tokens,
                        markdown),
                tokens, markdown);
    }

    @BeforeEach
    void setUp() {
        censorFactory = mock(CurrentUserCensorFactory.class);
        when(censorFactory.create()).thenReturn(Censor.unauthenticated(markupService));
        mapper = new DiscordCardMapper(censorFactory, new DiscordMarkdownConverter(BASE));
    }

    private static CatalogCategoryDescriptor<TestEntry> descriptor(final List<DetailSectionDescriptor<TestEntry>> sections) {
        return new CatalogCategoryDescriptor<>(CatalogArea.SPELL, TestEntry.class, List.of(), List.of(), sections, null);
    }

    private static Attributes<TestEntry> attributes(final AttributeField<TestEntry>... fields) {
        return new Attributes<>("Attributes", List.of(fields));
    }

    private static AttributeField<TestEntry> plain(final String label, final String value) {
        return AttributeField.plain(label, e -> value);
    }

    private static AttributeField<TestEntry> markup(final String label, final String value) {
        return AttributeField.markup(label, e -> value);
    }

    private CatalogDetailResult.GrantedProductEntry granted(final TestEntry entry,
                                                            final List<DetailSectionDescriptor<TestEntry>> sections) {
        return new CatalogDetailResult.GrantedProductEntry(CatalogArea.SPELL, descriptor(sections), entry, "fireball",
                Map.of(), Map.of(), List.of());
    }

    private DiscordCard card(final TestEntry entry, final DetailSectionDescriptor<TestEntry>... sections) {
        return mapper.toCard(granted(entry, List.of(sections)));
    }

    private static String text(final List<Embed> embeds) {
        StringBuilder all = new StringBuilder();
        for (Embed embed : embeds) {
            all.append(embed.title()).append('\n').append(embed.description()).append('\n');
            if (embed.fields() != null) {
                for (Field field : embed.fields()) {
                    all.append(field.name()).append('\n').append(field.value()).append('\n');
                }
            }
            if (embed.footer() != null) {
                all.append(embed.footer().text()).append('\n');
            }
        }
        return all.toString();
    }

    private static Publication publication(final String codexId, final String name, final int productId) {
        return new Publication(UUID.randomUUID(), codexId, name, productId, null, Set.of());
    }

    // ---------------------------------------------------------------- result types

    @Test
    void grantedEntryShowsHeaderAttributesAndSources() {
        TestEntry entry = new TestEntry(UUID.randomUUID(), "Fireball", Set.of("aysle", "core-earth"),
                Set.of("b-book", "a-book"), ClearanceLevel.ALPHA);
        var result = new CatalogDetailResult.GrantedProductEntry(CatalogArea.SPELL,
                descriptor(List.of(attributes(plain("Range", "Far")))), entry, "fireball",
                Map.of("aysle", "Aysle"), Map.of(), List.of(publication("a-book", "Alpha Book", 0)));

        DiscordCard card = mapper.toCard(result);

        assertThat(card.kind()).isEqualTo(DiscordCard.Kind.ENTRY);
        Embed front = card.front().getFirst();
        assertThat(front.title()).isEqualTo("Fireball");
        assertThat(front.url()).isEqualTo(BASE + "/spells/fireball");
        assertThat(front.description())
                .isEqualTo("*" + CatalogArea.SPELL.singularName() + "* · Aysle, core-earth · Clearance Alpha");
        assertThat(front.fields()).containsExactly(new Field("Range", "Far", true));
        assertThat(front.footer()).isEqualTo(new Footer("Source: Alpha Book, b-book"));
        assertThat(front.color()).isNotNull();
        assertThat(card.full()).isEqualTo(card.front());
    }

    @Test
    void headerWithoutCosmsAndClearanceIsJustTheAreaName() {
        DiscordCard card = card(new TestEntry("Fireball"), attributes(plain("Range", "Far")));

        assertThat(card.front().getFirst().description()).isEqualTo("*" + CatalogArea.SPELL.singularName() + "*");
        assertThat(card.front().getFirst().footer()).isNull();
    }

    @Test
    void publicReferenceEntryHasNoSourceFooter() {
        TestEntry entry = new TestEntry(UUID.randomUUID(), "Fireball", Set.of(), Set.of("a-book"), null);
        var result = new CatalogDetailResult.PublicReferenceEntry(CatalogArea.SPELL,
                descriptor(List.of(attributes(plain("Range", "Far")))), entry, "fireball", Map.of());

        DiscordCard card = mapper.toCard(result);

        assertThat(card.kind()).isEqualTo(DiscordCard.Kind.ENTRY);
        assertThat(card.front().getFirst().footer()).isNull();
        assertThat(card.front().getFirst().fields()).hasSize(1);
    }

    @Test
    void restrictedTeaserLinksToTheDriveThruProductPage() {
        var teaser = new EntryAccess.Teaser<ProductBoundEntry>(UUID.randomUUID(), "Fireball", EntityType.SPELL,
                new TreeSet<>(Set.of("a-book")));
        var result = new CatalogDetailResult.RestrictedTeaser(CatalogArea.SPELL, teaser,
                List.of(new RequiredProductRef("a-book", Optional.of(publication("a-book", "Alpha Book", 4711)))));

        DiscordCard card = mapper.toCard(result);

        assertThat(card.kind()).isEqualTo(DiscordCard.Kind.TEASER);
        assertThat(card.front()).isEqualTo(card.full());
        Embed embed = card.front().getFirst();
        assertThat(embed.title()).isEqualTo("Fireball");
        assertThat(embed.description()).contains("not registered")
                .contains("• [Alpha Book](https://www.drivethrurpg.com/product/4711)");
        assertThat(embed.fields()).isNull();
    }

    @Test
    void restrictedTeaserWithoutProductUrlLinksToThePublicationInTheWebReader() {
        var teaser = new EntryAccess.Teaser<ProductBoundEntry>(UUID.randomUUID(), "Fireball", EntityType.SPELL,
                new TreeSet<>(Set.of("a-book")));
        var result = new CatalogDetailResult.RestrictedTeaser(CatalogArea.SPELL, teaser,
                List.of(new RequiredProductRef("a-book", Optional.of(publication("a-book", "Alpha Book", 0)))));

        Embed embed = mapper.toCard(result).front().getFirst();

        assertThat(embed.description()).contains("• [Alpha Book](" + BASE + "/publications/a-book)");
    }

    @Test
    void restrictedTeaserWithoutPublicationNamesTheCodexId() {
        var teaser = new EntryAccess.Teaser<ProductBoundEntry>(UUID.randomUUID(), "Fireball", EntityType.SPELL,
                new TreeSet<>(Set.of("a-book")));
        var result = new CatalogDetailResult.RestrictedTeaser(CatalogArea.SPELL, teaser,
                List.of(new RequiredProductRef("a-book", Optional.empty())));

        Embed embed = mapper.toCard(result).front().getFirst();

        assertThat(embed.description()).endsWith("\n• a-book");
    }

    @Test
    void referenceTeaserIsRenderedLikeARestrictedTeaser() {
        var result = new CatalogDetailResult.ReferenceTeaser(CatalogArea.DECK, UUID.randomUUID(), "Destiny Deck",
                List.of(new RequiredProductRef("deck-box", Optional.empty())));

        DiscordCard card = mapper.toCard(result);

        assertThat(card.kind()).isEqualTo(DiscordCard.Kind.TEASER);
        assertThat(card.front().getFirst().title()).isEqualTo("Destiny Deck");
        assertThat(card.front().getFirst().description()).endsWith("• deck-box");
    }

    @Test
    void absentEntryGivesANotFoundCard() {
        DiscordCard card = mapper.toCard(new CatalogDetailResult.Absent(CatalogArea.SPELL));

        assertThat(card.kind()).isEqualTo(DiscordCard.Kind.ABSENT);
        assertThat(card.front().getFirst().title()).isEqualTo("Not found");
        assertThat(card.front().getFirst().description())
                .isEqualTo("There is no such entry in " + CatalogArea.SPELL.displayName() + ".");
        assertThat(card.full()).isEqualTo(card.front());
    }

    // ---------------------------------------------------------------- attribute fields

    @Test
    void plainAttributesAreNotRenderedAsMarkup() {
        DiscordCard card = card(new TestEntry("Fireball"), attributes(plain("Range", "  **Far**  ")));

        assertThat(card.front().getFirst().fields()).containsExactly(new Field("Range", "**Far**", true));
    }

    @Test
    void markupAttributesAreConvertedToDiscordMarkdown() {
        DiscordCard card = card(new TestEntry("Fireball"), attributes(markup("Effect", "**Burns**")));

        assertThat(card.front().getFirst().fields())
                .containsExactly(new Field("Effect", "**Burns**", true));
    }

    @Test
    void blankNullAndCensoredAwayAttributesAreSkipped() {
        DiscordCard card = card(new TestEntry("Fireball"), attributes(
                plain("Null", null),
                plain("Blank", "   "),
                markup("Censored", "<IF:sourcebook-aysle>OWNER-ONLY</IF>"),
                plain("Kept", "yes")));

        assertThat(card.front().getFirst().fields()).extracting(Field::name).containsExactly("Kept");
    }

    @Test
    void shortValuesAreInlineAndLongValuesAreNot() {
        String shortValue = "x".repeat(40);
        String longValue = "x".repeat(41);

        DiscordCard card = card(new TestEntry("Fireball"),
                attributes(plain("Short", shortValue), plain("Long", longValue)));

        assertThat(card.front().getFirst().fields()).containsExactly(
                new Field("Short", shortValue, true), new Field("Long", longValue, false));
    }

    @Test
    void overlongFieldValuesAreTruncated() {
        DiscordCard card = card(new TestEntry("Fireball"), attributes(plain("Long", "y".repeat(2000))));

        Field field = card.front().getFirst().fields().getFirst();
        assertThat(field.value()).hasSize(DiscordCardMapper.MAX_FIELD_VALUE).endsWith("…");
        assertThat(field.inline()).isFalse();
    }

    @Test
    void moreThan25AttributesAreSplitIntoSeveralFrontEmbeds() {
        List<AttributeField<TestEntry>> fields = IntStream.range(0, 30)
                .mapToObj(i -> plain("F" + i, "v" + i)).toList();
        var section = new Attributes<TestEntry>("Attributes", fields);
        var result = new CatalogDetailResult.GrantedProductEntry(CatalogArea.SPELL, descriptor(List.of(section)),
                new TestEntry(UUID.randomUUID(), "Fireball", Set.of(), Set.of("a-book"), null), "fireball",
                Map.of(), Map.of(), List.of());

        List<Embed> front = mapper.toCard(result).front();

        assertThat(front).hasSize(2);
        assertThat(front.get(0).title()).isEqualTo("Fireball");
        assertThat(front.get(0).url()).isNotNull();
        assertThat(front.get(0).description()).isNotNull();
        assertThat(front.get(0).fields()).hasSize(25);
        assertThat(front.get(0).footer()).isNull();
        assertThat(front.get(1).title()).isNull();
        assertThat(front.get(1).url()).isNull();
        assertThat(front.get(1).description()).isNull();
        assertThat(front.get(1).fields()).hasSize(5);
        assertThat(front.get(1).footer()).isEqualTo(new Footer("Source: a-book"));
    }

    @Test
    void entryWithoutAttributesStillHasAHeaderEmbed() {
        DiscordCard card = card(new TestEntry("Fireball"));

        assertThat(card.front()).hasSize(1);
        assertThat(card.front().getFirst().fields()).isNull();
        assertThat(card.front().getFirst().title()).isEqualTo("Fireball");
    }

    // ---------------------------------------------------------------- prose, references

    @Test
    void frontSideNeverContainsProse() {
        Map<String, String> notes = new LinkedHashMap<>();
        notes.put("Note", "SECRET-PROSE-MAP");
        DiscordCard card = card(new TestEntry("Fireball"),
                attributes(plain("Range", "Far")),
                new Prose<TestEntry>("Description", e -> "SECRET-PROSE"),
                new ProseMap<TestEntry>("Notes", e -> notes));

        String front = text(card.front());
        String full = text(card.full());

        assertThat(front).doesNotContain("SECRET-PROSE").doesNotContain("SECRET-PROSE-MAP")
                .doesNotContain("Description").doesNotContain("Notes");
        assertThat(full).contains("SECRET-PROSE").contains("SECRET-PROSE-MAP");
        assertThat(card.full()).hasSize(3);
        assertThat(card.full().get(1).title()).isEqualTo("Description");
        assertThat(card.full().get(2).title()).isEqualTo("Notes: Note");
    }

    @Test
    void emptyProseIsSkipped() {
        Map<String, String> notes = new LinkedHashMap<>();
        notes.put("Blank", "  ");
        notes.put("Gone", "<IF:sourcebook-aysle>OWNER-ONLY</IF>");
        notes.put("Null", null);
        DiscordCard card = card(new TestEntry("Fireball"),
                new Prose<TestEntry>("NullProse", e -> null),
                new Prose<TestEntry>("BlankProse", e -> " "),
                new Prose<TestEntry>("CensoredProse", e -> "<IF:sourcebook-aysle>OWNER-ONLY</IF>"),
                new ProseMap<TestEntry>("Notes", e -> notes),
                new ProseMap<TestEntry>("NoNotes", e -> null));

        assertThat(card.full()).hasSize(1);
    }

    @Test
    void embeddedReferencesAndGalleriesAreIgnoredInTheAttributeWalk() {
        DiscordCard card = card(new TestEntry("Fireball"),
                new EmbeddedReferences<TestEntry>("Spells", CatalogArea.SPELL, e -> List.of()),
                new ImageGallery<TestEntry>("Images", e -> List.of()));

        assertThat(card.front()).hasSize(1);
        assertThat(card.full()).hasSize(1);
    }

    @Test
    void embeddedReferencesGetTheirOwnEmbedOnTheFullCardOnly() {
        Map<String, List<LinkedEntryRef>> refs = new LinkedHashMap<>();
        refs.put("Empty", List.of());
        refs.put("Related", List.of(
                new LinkedEntryRef(UUID.randomUUID(), "Ice", "ice", CatalogArea.SPELL),
                new LinkedEntryRef(UUID.randomUUID(), "Wind", "wind", CatalogArea.SPELL)));
        var result = new CatalogDetailResult.GrantedProductEntry(CatalogArea.SPELL, descriptor(List.of()),
                new TestEntry("Fireball"), "fireball", Map.of(), refs, List.of());

        DiscordCard card = mapper.toCard(result);

        assertThat(card.front()).hasSize(1);
        assertThat(card.full()).hasSize(2);
        Embed references = card.full().get(1);
        assertThat(references.title()).isEqualTo("References");
        assertThat(references.fields()).containsExactly(new Field("Related",
                "[Ice](" + BASE + "/spells/ice), [Wind](" + BASE + "/spells/wind)", false));
    }

    @Test
    void onlyEmptyReferenceGroupsGiveNoReferencesEmbed() {
        var result = new CatalogDetailResult.GrantedProductEntry(CatalogArea.SPELL, descriptor(List.of()),
                new TestEntry("Fireball"), "fireball", Map.of(), Map.of("Empty", List.of()), List.of());

        assertThat(mapper.toCard(result).full()).hasSize(1);
    }

    @Test
    void referenceGroupsAreCappedAt25() {
        Map<String, List<LinkedEntryRef>> refs = new LinkedHashMap<>();
        for (int i = 0; i < 30; i++) {
            refs.put("G" + i, List.of(new LinkedEntryRef(UUID.randomUUID(), "E" + i, "e" + i, CatalogArea.SPELL)));
        }
        var result = new CatalogDetailResult.GrantedProductEntry(CatalogArea.SPELL, descriptor(List.of()),
                new TestEntry("Fireball"), "fireball", Map.of(), refs, List.of());

        Embed references = mapper.toCard(result).full().get(1);

        assertThat(references.fields()).hasSize(25);
    }

    // ---------------------------------------------------------------- censoring

    @Test
    void sameEntryRendersDifferentlyForAnonymousAndOwner() {
        var sections = List.<DetailSectionDescriptor<TestEntry>>of(
                attributes(markup("Effect", GATED)),
                new Prose<TestEntry>("Description", e -> GATED));
        var result = granted(new TestEntry("Fireball"), sections);

        when(censorFactory.create()).thenReturn(Censor.unauthenticated(markupService));
        DiscordCard anonymous = mapper.toCard(result);
        when(censorFactory.create()).thenReturn(Censor.of(markupService, Set.of("sourcebook-aysle")));
        DiscordCard owner = mapper.toCard(result);

        assertThat(text(anonymous.full())).contains("TEASER-TEXT").doesNotContain("OWNER-ONLY");
        assertThat(text(owner.full())).contains("OWNER-ONLY").doesNotContain("TEASER-TEXT");
        assertThat(anonymous.full()).isNotEqualTo(owner.full());
        assertThat(anonymous.front()).isNotEqualTo(owner.front());
        assertThat(text(anonymous.front())).contains("TEASER-TEXT");
        assertThat(text(owner.front())).contains("OWNER-ONLY");
    }

    // ---------------------------------------------------------------- list

    @Test
    void emptyListSaysSo() {
        Embed embed = mapper.toList(CatalogArea.SPELL, List.of());

        assertThat(embed.title()).isEqualTo(CatalogArea.SPELL.displayName() + " (0)");
        assertThat(embed.description()).isEqualTo("No entries.");
        assertThat(embed.url()).isEqualTo(BASE + "/spells");
    }

    @Test
    void listShowsLinkedEntries() {
        Embed embed = mapper.toList(CatalogArea.SPELL, List.of(
                new ResolvedEntry(new TestEntry("Fireball"), "fireball"),
                new ResolvedEntry(new TestEntry("Ice"), "ice")));

        assertThat(embed.title()).isEqualTo(CatalogArea.SPELL.displayName() + " (2)");
        assertThat(embed.description())
                .isEqualTo("• [Fireball](" + BASE + "/spells/fireball)\n• [Ice](" + BASE + "/spells/ice)");
    }

    @Test
    void listWithoutBaseUrlHasNoLinks() {
        DiscordCardMapper noBase = new DiscordCardMapper(censorFactory, new DiscordMarkdownConverter(null));

        Embed embed = noBase.toList(CatalogArea.SPELL, List.of(new ResolvedEntry(new TestEntry("Fireball"), "f")));

        assertThat(embed.description()).isEqualTo("• Fireball");
        assertThat(embed.url()).isNull();
    }

    @Test
    void listExceedingTheBudgetReportsTheRemainder() {
        List<ResolvedEntry> entries = IntStream.range(0, 200)
                .mapToObj(i -> new ResolvedEntry(new TestEntry("Entry " + "x".repeat(40) + i), "slug-" + i))
                .toList();

        Embed embed = mapper.toList(CatalogArea.SPELL, entries);

        assertThat(embed.title()).endsWith("(200)");
        assertThat(embed.description().length()).isLessThanOrEqualTo(DiscordCardMapper.MAX_DESCRIPTION);
        assertThat(embed.description()).matches("(?s).*… and \\d+ more in the web reader\\.");
        long shown = embed.description().lines().filter(l -> l.startsWith("•")).count();
        assertThat(embed.description()).contains("… and " + (200 - shown) + " more");
    }

    // ---------------------------------------------------------------- member list

    @Test
    void memberListNamesTheListAndLinksTheListAndItsMembers() {
        Embed embed = mapper.toMemberList(CatalogArea.SPELL_LIST, "Cantrips", "cantrips", CatalogArea.SPELL, List.of(
                new ResolvedEntry(new TestEntry("Light"), "light"),
                new ResolvedEntry(new TestEntry("Mage Hand"), "mage-hand")));

        assertThat(embed.title()).isEqualTo("Spell List: Cantrips (2)");
        assertThat(embed.url()).isEqualTo(BASE + "/spell-lists/cantrips");
        assertThat(embed.description())
                .isEqualTo("• [Light](" + BASE + "/spells/light)\n• [Mage Hand](" + BASE + "/spells/mage-hand)");
        assertThat(embed.color()).isEqualTo(mapper.toList(CatalogArea.SPELL_LIST, List.of()).color());
    }

    @Test
    void emptyMemberListSaysSo() {
        Embed embed = mapper.toMemberList(CatalogArea.PERK_GROUP, "Combat", "combat", CatalogArea.PERK, List.of());

        assertThat(embed.title()).isEqualTo("Perk Group: Combat (0)");
        assertThat(embed.url()).isEqualTo(BASE + "/groups/combat");
        assertThat(embed.description()).isEqualTo("No entries.");
    }

    @Test
    void memberListExceedingTheBudgetReportsTheRemainderAndKeepsTheTitleShort() {
        List<ResolvedEntry> entries = IntStream.range(0, 200)
                .mapToObj(i -> new ResolvedEntry(new TestEntry("Entry " + "x".repeat(40) + i), "slug-" + i))
                .toList();

        Embed embed = mapper.toMemberList(CatalogArea.MIRACLE_LIST, "L".repeat(300), "long", CatalogArea.MIRACLE,
                entries);

        assertThat(embed.title()).hasSize(DiscordCardMapper.MAX_TITLE).startsWith("Miracle List: L").endsWith("…");
        assertThat(embed.description().length()).isLessThanOrEqualTo(DiscordCardMapper.MAX_DESCRIPTION);
        long shown = embed.description().lines().filter(l -> l.startsWith("•")).count();
        assertThat(embed.description()).endsWith("… and " + (200 - shown) + " more in the web reader.");
        assertThat(embed.description()).contains(BASE + "/miracles/slug-0");
    }

    @Test
    void unknownListNamesTheListArea() {
        Embed embed = mapper.toUnknownList(CatalogArea.POWER_LIST);

        assertThat(embed.title()).isEqualTo("Unknown list.");
        assertThat(embed.description()).isEqualTo("There is no such list in Power Lists.");
        assertThat(embed.url()).isNull();
    }

    // ---------------------------------------------------------------- limits

    private static Embed bigEmbed(final int characters) {
        return new Embed(null, null, "d".repeat(characters), null, null, null);
    }

    @Test
    void tenEmbedsAreKeptAndMoreAreReplacedByAPointer() {
        List<Embed> ten = IntStream.range(0, 10).mapToObj(i -> bigEmbed(10)).toList();
        List<Embed> twelve = IntStream.range(0, 12).mapToObj(i -> bigEmbed(10)).toList();

        assertThat(DiscordCardMapper.withinMessageLimits(ten, "https://x/y")).isEqualTo(ten);
        List<Embed> limited = DiscordCardMapper.withinMessageLimits(twelve, "https://x/y");
        assertThat(limited).hasSize(10);
        assertThat(limited.subList(0, 9)).isEqualTo(twelve.subList(0, 9));
        assertThat(limited.getLast().description()).isEqualTo("Read the full entry: https://x/y");
    }

    @Test
    void pointerWithoutUrlPointsToTheWebReader() {
        List<Embed> twelve = IntStream.range(0, 12).mapToObj(i -> bigEmbed(10)).toList();

        List<Embed> limited = DiscordCardMapper.withinMessageLimits(twelve, null);

        assertThat(limited.getLast().description()).isEqualTo("Read the full entry in the web reader.");
    }

    @Test
    void embedsBeyondTheCharacterBudgetAreReplacedByAPointer() {
        List<Embed> embeds = List.of(bigEmbed(2500), bigEmbed(2500), bigEmbed(2500));

        List<Embed> limited = DiscordCardMapper.withinMessageLimits(embeds, "https://x/y");

        assertThat(limited).hasSize(3);
        assertThat(limited.get(0)).isEqualTo(embeds.get(0));
        assertThat(limited.get(1)).isEqualTo(embeds.get(1));
        assertThat(limited.get(2).description()).startsWith("Read the full entry");
        assertThat(limited.stream().mapToInt(Embed::characterCount).sum())
                .isLessThanOrEqualTo(DiscordCardMapper.MAX_MESSAGE_CHARACTERS);
    }

    @Test
    void tooBigFirstEmbedDropsFieldsUntilItFits() {
        List<Field> fields = IntStream.range(0, 10).mapToObj(i -> new Field("n", "v".repeat(1000), false)).toList();
        Embed huge = new Embed("Title", "https://x/y", "desc", 5, fields, new Footer("foot"));

        List<Embed> limited = DiscordCardMapper.withinMessageLimits(List.of(huge), "https://x/y");

        assertThat(limited).hasSize(2);
        Embed shrunk = limited.getFirst();
        assertThat(shrunk.title()).isEqualTo("Title");
        assertThat(shrunk.url()).isEqualTo("https://x/y");
        assertThat(shrunk.description()).isEqualTo("desc");
        assertThat(shrunk.color()).isEqualTo(5);
        assertThat(shrunk.footer()).isEqualTo(new Footer("foot"));
        assertThat(shrunk.fields()).hasSizeLessThan(10);
        assertThat(shrunk.characterCount() + limited.getLast().characterCount())
                .isLessThanOrEqualTo(DiscordCardMapper.MAX_MESSAGE_CHARACTERS);
    }

    @Test
    void tooBigFirstEmbedWithoutFieldsShortensTheDescription() {
        Embed huge = new Embed("Title", null, "d".repeat(7000), null, null, null);

        List<Embed> limited = DiscordCardMapper.withinMessageLimits(List.of(huge), null);

        assertThat(limited).hasSize(2);
        Embed shrunk = limited.getFirst();
        assertThat(shrunk.description()).endsWith("…").hasSizeLessThan(7000);
        assertThat(shrunk.characterCount() + limited.getLast().characterCount())
                .isLessThanOrEqualTo(DiscordCardMapper.MAX_MESSAGE_CHARACTERS);
    }

    @Test
    void tooBigFirstEmbedWithFieldsAndOverlongDescriptionDropsFieldsAndShortens() {
        Embed huge = new Embed("Title", null, "d".repeat(6500),
                null, List.of(new Field("n", "v", false)), null);

        List<Embed> limited = DiscordCardMapper.withinMessageLimits(List.of(huge), null);

        assertThat(limited.getFirst().fields()).isNull();
        assertThat(limited.getFirst().description()).endsWith("…");
    }

    @Test
    void fullCardIsReducedToTheMessageLimits() {
        String paragraph = "word ".repeat(1000);
        DiscordCard card = card(new TestEntry("Fireball"),
                attributes(plain("Range", "Far")),
                new Prose<TestEntry>("One", e -> paragraph),
                new Prose<TestEntry>("Two", e -> paragraph));

        assertThat(card.front()).hasSize(1);
        assertThat(card.full()).hasSize(3);
        assertThat(card.full().getLast().description()).startsWith("Read the full entry: " + BASE + "/spells/fireball");
        assertThat(card.full().stream().mapToInt(Embed::characterCount).sum())
                .isLessThanOrEqualTo(DiscordCardMapper.MAX_MESSAGE_CHARACTERS);
    }

    @Test
    void truncateKeepsShortTextAndCutsLongText() {
        assertThat(DiscordCardMapper.truncate("abc", 3)).isEqualTo("abc");
        assertThat(DiscordCardMapper.truncate("abcd", 3)).isEqualTo("ab…");
    }
}
