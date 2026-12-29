/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Change;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Issue;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Kind;
import de.paladinsinn.torg.codex.application.service.EditorialCodecs.Codec;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.Faction;
import de.paladinsinn.torg.codex.domain.model.FactionSlug;
import de.paladinsinn.torg.core.domain.rules.DifficultyNumber;
import de.paladinsinn.torg.codex.domain.model.Item;
import de.paladinsinn.torg.codex.domain.model.Miracle;
import de.paladinsinn.torg.codex.domain.model.MiracleList;
import de.paladinsinn.torg.codex.domain.model.Perk;
import de.paladinsinn.torg.codex.domain.model.PerkGroup;
import de.paladinsinn.torg.codex.domain.model.Power;
import de.paladinsinn.torg.codex.domain.model.PowerList;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Race;
import de.paladinsinn.torg.codex.domain.model.Shard;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.SpellList;
import de.paladinsinn.torg.codex.domain.model.Tag;
import de.paladinsinn.torg.codex.domain.model.Threat;
import de.paladinsinn.torg.codex.domain.model.Vehicle;
import de.paladinsinn.torg.codex.domain.model.VehicleWeapon;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;

import static de.paladinsinn.torg.codex.application.service.EditorialCodecs.INVALID;
import static de.paladinsinn.torg.codex.application.service.EditorialCodecs.issue;
import static de.paladinsinn.torg.codex.application.service.EditorialCodecs.leaf;

/**
 * Allowlisted, typed editorial field descriptors of all 17 catalog categories and the conversion between domain
 * records and editorial values. Omitted values keep the saved state; equivalent submissions are no change, so
 * untouched legacy source is preserved byte for byte. Collection memberships are relationship fields on both
 * sides: list members, the perks of a group and unlocking perks on the collection, and the named lists of a spell,
 * miracle or power and the single group of a perk on the member (FR-019). They change only through UUID deltas
 * validated by {@link EditorialRelationships}, and their values list only the members the caller may read.
 */
public final class EditorialFields {
    static final String NAME = "name";
    static final String PUBLICATIONS = "publications";
    static final String CLEARANCE = "clearanceLevel";
    static final String CODEX_ID = "codexId";
    static final String SLUG = "slug";
    static final String COSMS = "cosms";
    static final String TEXT = "text";
    static final String PERKS = "perks";
    static final String UNLOCKING_PERKS = "unlockingPerks";
    static final String LISTS = "lists";
    static final String GROUP = "group";
    static final String COSM = "cosm";
    static final String SYSTEM_NAME = "systemName";
    static final String FAVICON = "favicon";
    /** The longest name and system name of a faction, as in the DCIS, which takes the factions over (ADR-043). */
    static final int MAX_FACTION_NAME = 100;
    /** The longest description of a faction, as in the DCIS. */
    static final int MAX_FACTION_TEXT = 5000;
    private static final UUID NEW_RECORD = new UUID(0L, 0L);
    private static final Pattern IDENTIFIER = Pattern.compile("[a-z0-9]++(?:-[a-z0-9]++)*+");
    private static final int MAX_IDENTIFIER_LENGTH = 128;
    private static final Map<CatalogArea, Category> CATEGORIES = categories();

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) requires a declared private constructor in a utility class.
    private EditorialFields() {
    }

    /** Whether a field may be changed. */
    enum Access {
        /** On creation and update. */
        ALWAYS,
        /** Only on creation; immutable identifiers. */
        CREATE_ONLY,
        /** Only by editors-in-chief, such as storefront identifiers. */
        CHIEF,
        /** Never through this field. */
        NEVER,
        /** Only through relationship deltas, on creation and update. */
        RELATION
    }

    /**
     * An allowlisted field.
     * @param key value key
     * @param label label
     * @param codec typed conversion
     * @param required whether a value is required
     * @param access when the field may be changed
     * @param targetArea referenced area, or {@code null}
     * @param getter domain value of a record
     */
    record Prop(String key, String label, Codec codec, boolean required, Access access, String targetArea,
                Function<CatalogEntry, Object> getter) {
        Field field(boolean create, boolean chief) {
            boolean mutable = switch (access) {
                case ALWAYS, RELATION -> true;
                case CREATE_ONLY -> create;
                case CHIEF -> chief;
                case NEVER -> false;
            };
            List<String> choices = codec.kind() == Kind.ENUM ? EditorialCodecs.clearanceChoices() : List.of();
            return new Field(key, label, codec.kind(), required, mutable, codec.repeated(), choices, codec.children(),
                    targetArea, access == Access.RELATION);
        }
    }

    /** Builds a record of a category from typed values. */
    @FunctionalInterface
    interface Builder {
        CatalogEntry build(Values values);
    }

    /**
     * Typed values of a record under construction.
     * @param id record identity
     * @param slugSeed persisted slug seed
     * @param saved stored record, or {@code null} on creation
     * @param map domain values keyed by field key
     */
    record Values(UUID id, String slugSeed, CatalogEntry saved, Map<String, Object> map) {
        String text(String key) {
            return (String) map.get(key);
        }

        boolean flag(String key) {
            return Boolean.TRUE.equals(map.get(key));
        }

        ClearanceLevel clearance() {
            return (ClearanceLevel) map.get(CLEARANCE);
        }

        @SuppressWarnings("unchecked")
        <T> T get(String key) {
            return (T) map.get(key);
        }

        <E extends CatalogEntry, T> T kept(Class<E> type, Function<E, T> getter, T empty) {
            return type.isInstance(saved) ? getter.apply(type.cast(saved)) : empty;
        }
    }

    /** Checks the values of a record beyond the single fields. */
    @FunctionalInterface
    interface Rule {
        void check(Map<String, Object> values, List<Issue> issues);
    }

    /**
     * A category definition.
     * @param props allowlisted fields
     * @param builder record construction
     * @param initial domain values that a creation starts with, keyed by field key
     * @param rule rule of the identifiers and values of the category
     */
    record Category(List<Prop> props, Builder builder, Map<String, Object> initial, Rule rule) {
        // Explicit constructor: this record overload supplies no initial values and the common rule as defaults.
        Category(List<Prop> props, Builder builder) {
            this(props, builder, Map.of(), EditorialFields::identifiers);
        }

        Object start(Prop prop) {
            return initial.getOrDefault(prop.key(), prop.codec().empty());
        }

        Optional<Prop> prop(String key) {
            return props.stream().filter(prop -> prop.key().equals(key)).findFirst();
        }
    }

    /**
     * Result of merging a change into a record.
     * @param proposed the proposed record
     * @param denied whether a chief-only field was changed by another editor
     * @param added newly added reference values per field key, for existence checks
     */
    record Merge(CatalogEntry proposed, boolean denied, Map<String, Set<Object>> added) {
    }

    static boolean supported(CatalogArea area) {
        return CATEGORIES.containsKey(area);
    }

    /** Field descriptors of a category for creation or update. */
    static List<Field> fields(CatalogArea area, boolean create, boolean chief) {
        return category(area).props().stream().map(prop -> prop.field(create, chief)).toList();
    }

    /** Editorial values of a record without its relationship fields, which depend on the caller's scope. */
    static Map<String, Object> values(CatalogEntry entry) {
        Map<String, Object> values = new LinkedHashMap<>();
        category(entry.catalogArea()).props().stream().filter(prop -> prop.access() != Access.RELATION)
                .forEach(prop -> values.put(prop.key(), prop.codec().render(prop.getter().apply(entry))));
        return values;
    }

    /** Editorial values that a creation of the category starts with. */
    static Map<String, Object> initialValues(CatalogArea area) {
        Category category = category(area);
        Map<String, Object> values = new LinkedHashMap<>();
        category.props().stream().filter(prop -> category.initial().containsKey(prop.key()))
                .forEach(prop -> values.put(prop.key(), prop.codec().render(category.start(prop))));
        return values;
    }

    /** The images of a record that are set, keyed by field key; none for {@code null}. */
    static Map<String, UUID> images(CatalogEntry entry) {
        Map<String, UUID> images = new LinkedHashMap<>();
        if (entry != null) {
            category(entry.catalogArea()).props().stream().filter(prop -> prop.codec().kind() == Kind.IMAGE
                    && prop.getter().apply(entry) != null)
                    .forEach(prop -> images.put(prop.key(), (UUID) prop.getter().apply(entry)));
        }
        return images;
    }

    /** Relationship fields of a category, in descriptor order. */
    static List<Prop> relationships(CatalogArea area) {
        return category(area).props().stream().filter(prop -> prop.access() == Access.RELATION).toList();
    }

    /** Relationship field of a category, if the key names one. */
    static Optional<Prop> relationship(CatalogArea area, String key) {
        return category(area).prop(key).filter(prop -> prop.access() == Access.RELATION);
    }

    /** Text-valued fields of a record, including nested ones, as scanned for Codex markup. */
    static Map<String, String> texts(CatalogEntry entry) {
        Map<String, String> texts = new LinkedHashMap<>();
        if (entry != null) {
            category(entry.catalogArea()).props().stream().filter(prop -> prop.access() != Access.RELATION)
                    .forEach(prop -> prop.codec().texts(prop.key(), prop.getter().apply(entry), texts));
        }
        return texts;
    }

    /**
     * The location of a text fragment as reported to editors: the field path, except that fragments of repeated
     * values are reported at their field, because their paths can be derived from the values themselves.
     *
     * @param area category
     * @param textKey key of the fragment in {@link #texts(CatalogEntry)}
     * @return a location that does not echo source
     */
    static String location(CatalogArea area, String textKey) {
        int dot = textKey.indexOf('.');
        if (dot < 0) {
            return textKey;
        }
        String key = textKey.substring(0, dot);
        return category(area).prop(key).filter(prop -> !prop.codec().repeated()).map(prop -> textKey).orElse(key);
    }

    /** Preview sections: label and plain or Markdown value of every filled field except identity and assignment. */
    static List<Map.Entry<Field, String>> previewValues(CatalogEntry entry) {
        List<Map.Entry<Field, String>> values = new ArrayList<>();
        for (Prop prop : category(entry.catalogArea()).props()) {
            if (Set.of(NAME, PUBLICATIONS, CLEARANCE, CODEX_ID, SLUG).contains(prop.key())
                    || prop.codec().kind() == Kind.REFERENCE || prop.codec().kind() == Kind.IMAGE) {
                continue;
            }
            Object value = prop.getter().apply(entry);
            String text = prop.codec().kind() == Kind.MARKDOWN ? (String) value : prop.codec().plain(value);
            if (text != null && !text.isBlank()) {
                values.add(Map.entry(prop.field(false, false), text));
            }
        }
        return values;
    }

    /**
     * Applies a change to a stored record, or to an empty record when {@code saved} is {@code null}.
     *
     * @param area category
     * @param saved stored record, or {@code null} on creation
     * @param change submitted change
     * @param chief whether the editor is an editor-in-chief
     * @param issues collected diagnostics
     * @return the merge result
     */
    static Merge merge(CatalogArea area, CatalogEntry saved, Change change, boolean chief, List<Issue> issues) {
        Category category = category(area);
        boolean create = saved == null;
        Map<String, Object> values = new LinkedHashMap<>();
        category.props().forEach(prop -> values.put(prop.key(), create ? category.start(prop) : prop.getter().apply(saved)));
        change.relationships().keySet().stream().filter(key -> category.prop(key)
                .filter(prop -> prop.access() == Access.RELATION).isEmpty()).forEach(key -> issues.add(unknown(key)));
        boolean denied = false;
        Map<String, Set<Object>> added = new LinkedHashMap<>();
        for (var entry : change.values().entrySet()) {
            Optional<Prop> found = category.prop(entry.getKey());
            if (found.isEmpty()) {
                issues.add(unknown(entry.getKey()));
                continue;
            }
            Prop prop = found.get();
            if (prop.access() == Access.RELATION) {
                issues.add(issue(prop.key(), "relationship", "Change members with a relationship delta."));
                continue;
            }
            Object parsed = prop.codec().parse(prop.key(), entry.getValue(), issues);
            Object current = values.get(prop.key());
            if (parsed == INVALID || prop.codec().same(parsed, current)) {
                continue;
            }
            if (!prop.field(create, chief).mutable()) {
                if (prop.access() == Access.CHIEF) {
                    denied = true;
                } else {
                    issues.add(issue(prop.key(), "immutable", "This field cannot be changed here."));
                }
                continue;
            }
            values.put(prop.key(), parsed);
            if (prop.targetArea() != null) {
                added.put(prop.key(), additions(prop, parsed, current));
            }
        }
        required(category, values, issues);
        category.rule().check(values, issues);
        UUID id = create ? NEW_RECORD : saved.id();
        String seed = create ? null : saved.slugSeed();
        return new Merge(category.builder().build(new Values(id, seed, saved, values)), denied, added);
    }

    /** Rebuilds a record with another identity, such as the generated UUID of a creation. */
    static CatalogEntry withId(CatalogEntry entry, UUID id) {
        Category category = category(entry.catalogArea());
        Map<String, Object> values = new LinkedHashMap<>();
        category.props().forEach(prop -> values.put(prop.key(), prop.getter().apply(entry)));
        return category.builder().build(new Values(id, entry.slugSeed(), entry, values));
    }

    /** Reference field of a category, if the key names one. */
    static Optional<Prop> reference(CatalogArea area, String key) {
        return category(area).prop(key).filter(prop -> prop.targetArea() != null);
    }

    private static Set<Object> additions(Prop prop, Object parsed, Object current) {
        Set<Object> now = new java.util.HashSet<>(references(parsed));
        now.removeAll(references(current));
        return now;
    }

    private static Set<Object> references(Object value) {
        return switch (value) {
            case null -> Set.of();
            case Set<?> set -> Set.copyOf(set);
            // Weaponry is the only list-valued reference property.
            case List<?> list -> Set.copyOf(list.stream().map(VehicleWeapon.class::cast)
                    .map(VehicleWeapon::weaponId).toList());
            default -> Set.of(value);
        };
    }

    private static void required(Category category, Map<String, Object> values, List<Issue> issues) {
        for (Prop prop : category.props()) {
            if (prop.required() && prop.codec().missing(values.get(prop.key()))
                    && issues.stream().noneMatch(issue -> issue.field().equals(prop.key()))) {
                issues.add(issue(prop.key(), "required", PUBLICATIONS.equals(prop.key())
                        ? "Assign at least one publication." : "This field is required."));
            }
        }
    }

    private static void identifiers(Map<String, Object> values, List<Issue> issues) {
        for (String key : List.of(CODEX_ID, SLUG)) {
            if (values.get(key) instanceof String identifier && (identifier.length() > MAX_IDENTIFIER_LENGTH
                    || !IDENTIFIER.matcher(identifier).matches())) {
                issues.add(issue(key, "format", "Use lowercase letters, digits and single hyphens."));
            }
        }
    }

    private static Issue unknown(String key) {
        return issue(key, "unknown-field", "This field does not exist for the category.");
    }

    private static Category category(CatalogArea area) {
        Category category = CATEGORIES.get(area);
        if (category == null) {
            throw new IllegalArgumentException("Unsupported editorial category " + area);
        }
        return category;
    }

    private static Prop prop(String key, String label, Codec codec, Function<CatalogEntry, Object> getter) {
        return new Prop(key, label, codec, false, Access.ALWAYS, null, getter);
    }

    private static Prop text(String key, String label, Function<CatalogEntry, Object> getter) {
        return prop(key, label, EditorialCodecs.text(Kind.TEXT), getter);
    }

    private static Prop markdown(String key, String label, Function<CatalogEntry, Object> getter) {
        return prop(key, label, EditorialCodecs.text(Kind.MARKDOWN), getter);
    }

    private static List<Prop> common(boolean productBound) {
        List<Prop> props = new ArrayList<>();
        props.add(new Prop(NAME, "Name", EditorialCodecs.text(Kind.TEXT), true, Access.ALWAYS, null, CatalogEntry::name));
        if (productBound) {
            props.add(new Prop(PUBLICATIONS, "Publications", EditorialCodecs.keys(Kind.REFERENCE), true, Access.ALWAYS,
                    CatalogArea.PUBLICATION.slug(), e -> ((ProductBoundEntry) e).products()));
        }
        props.add(prop(CLEARANCE, "Clearance level", EditorialCodecs.clearance(), e -> e.clearance().orElse(null)));
        return props;
    }

    private static Prop cosms() {
        return new Prop(COSMS, "Cosms", EditorialCodecs.keys(Kind.REFERENCE), false, Access.ALWAYS,
                CatalogArea.COSM.slug(), EditorialFields::storedCosms);
    }

    /** The stored cosm references, not their normalized reader form, so untouched values are kept as they are. */
    private static Object storedCosms(CatalogEntry entry) {
        return switch (entry) {
            case Item e -> e.cosms();
            case Perk e -> e.cosms();
            case Shard e -> e.cosms();
            case Threat e -> e.cosms();
            case Vehicle e -> e.cosms();
            case SpellList e -> e.cosms();
            case MiracleList e -> e.cosms();
            case PowerList e -> e.cosms();
            default -> Set.of();
        };
    }

    private static Prop unlockingPerks(Function<CatalogEntry, Object> getter) {
        return relation(UNLOCKING_PERKS, "Unlocking perks", CatalogArea.PERK, getter);
    }

    private static Prop relation(String key, String label, CatalogArea target, Function<CatalogEntry, Object> getter) {
        return new Prop(key, label, EditorialCodecs.keys(Kind.REFERENCE), false, Access.RELATION, target.slug(), getter);
    }

    private static Prop skills(Function<CatalogEntry, Object> getter) {
        return prop("requiredSkills", "Required skills", EditorialCodecs.rows(leaf("skill", "Skill", Kind.TEXT, true),
                leaf("value", "Value", Kind.INTEGER, true), true), getter);
    }

    @SafeVarargs
    private static List<Prop> props(List<Prop> head, Prop... tail) {
        List<Prop> props = new ArrayList<>(head);
        props.addAll(List.of(tail));
        return List.copyOf(props);
    }

    private static Set<String> set(Values v, String key) {
        Set<String> set = v.get(key);
        return set == null ? Set.of() : set;
    }

    private static Map<CatalogArea, Category> categories() {
        Map<CatalogArea, Category> categories = new EnumMap<>(CatalogArea.class);
        categories.put(CatalogArea.COSM, cosm());
        categories.put(CatalogArea.RACE, race());
        categories.put(CatalogArea.PERK, perk());
        categories.put(CatalogArea.PERK_GROUP, perkGroup());
        categories.put(CatalogArea.SPELL, spell());
        categories.put(CatalogArea.SPELL_LIST, spellList());
        categories.put(CatalogArea.MIRACLE, miracle());
        categories.put(CatalogArea.MIRACLE_LIST, miracleList());
        categories.put(CatalogArea.POWER, power());
        categories.put(CatalogArea.POWER_LIST, powerList());
        categories.put(CatalogArea.ITEM, item());
        categories.put(CatalogArea.VEHICLE, vehicle());
        categories.put(CatalogArea.SHARD, shard());
        categories.put(CatalogArea.THREAT, threat());
        categories.put(CatalogArea.PUBLICATION, publication());
        categories.put(CatalogArea.TAG, tag());
        categories.put(CatalogArea.FACTION, faction());
        return Map.copyOf(categories);
    }

    private static Category cosm() {
        List<Prop> props = new ArrayList<>(common(true));
        props.add(1, new Prop(SLUG, "Slug", EditorialCodecs.text(Kind.TEXT), true, Access.CREATE_ONLY, null,
                e -> ((Cosm) e).slug()));
        props = props(props,
                prop("axioms", "Axioms", EditorialCodecs.rows(leaf("axiom", "Axiom", Kind.TEXT, true),
                        leaf("value", "Value", Kind.INTEGER, true), true), e -> ((Cosm) e).axioms()),
                markdown(TEXT, "Text", e -> ((Cosm) e).text()),
                markdown("worldLaws", "World laws", e -> ((Cosm) e).worldLaws()));
        return new Category(props, v -> new Cosm(v.id(), v.text(SLUG), v.text(NAME), v.clearance(), set(v, PUBLICATIONS),
                v.get("axioms"), v.text(TEXT), v.text("worldLaws")));
    }

    private static Category race() {
        return new Category(props(common(true),
                prop("major", "Major race", EditorialCodecs.bool(), e -> ((Race) e).major()),
                prop("attributeLimits", "Attribute limits", EditorialCodecs.rows(
                        leaf("attribute", "Attribute", Kind.TEXT, true), leaf("value", "Value", Kind.INTEGER, true), true),
                        e -> ((Race) e).attributeLimits()),
                markdown("abilities", "Abilities", e -> ((Race) e).abilities()),
                markdown(TEXT, "Text", e -> ((Race) e).text()),
                markdown("perkText", "Racial perks", e -> ((Race) e).perkText())),
                v -> new Race(v.id(), v.text(NAME), v.clearance(), set(v, PUBLICATIONS), v.flag("major"),
                        v.get("attributeLimits"), v.text("abilities"), v.text(TEXT), v.text("perkText"), v.slugSeed()));
    }

    private static Category perk() {
        return new Category(props(common(true),
                prop("contradiction", "Contradiction", EditorialCodecs.bool(), e -> ((Perk) e).contradiction()),
                cosms(),
                new Prop(GROUP, "Perk group", EditorialCodecs.reference(), false, Access.RELATION,
                        CatalogArea.PERK_GROUP.slug(), e -> ((Perk) e).group()),
                markdown("prerequisites", "Prerequisites", e -> ((Perk) e).prerequisites()),
                markdown(TEXT, "Text", e -> ((Perk) e).text())),
                v -> new Perk(v.id(), v.text(NAME), v.clearance(), set(v, PUBLICATIONS), v.flag("contradiction"),
                        set(v, COSMS), v.text(GROUP), v.text("prerequisites"), v.text(TEXT), v.slugSeed()));
    }

    private static Category perkGroup() {
        return new Category(props(common(true),
                markdown(TEXT, "Text", e -> ((PerkGroup) e).text()),
                markdown("infos", "Additional information", e -> ((PerkGroup) e).infos()),
                relation(PERKS, "Perks", CatalogArea.PERK, e -> Set.of())),
                v -> new PerkGroup(v.id(), v.text(NAME), v.clearance(), set(v, PUBLICATIONS), v.text(TEXT), v.text("infos"),
                        v.slugSeed()));
    }

    private static List<Prop> casting(Function<CatalogEntry, Object> axiom, Function<CatalogEntry, Object> skills,
                                      Function<CatalogEntry, Object> time, Function<CatalogEntry, Object> dn,
                                      Function<CatalogEntry, Object> range, Function<CatalogEntry, Object> duration) {
        return props(common(true), text("axiom", "Axiom", axiom), skills(skills),
                text("castingTime", "Casting time", time), prop("dn", "Difficulty", EditorialCodecs.difficulty(), dn),
                text("range", "Range", range), text("duration", "Duration", duration));
    }

    private static Category spell() {
        return new Category(props(casting(e -> ((Spell) e).axiom(), e -> ((Spell) e).requiredSkills(),
                        e -> ((Spell) e).castingTime(), e -> ((Spell) e).dn(), e -> ((Spell) e).range(),
                        e -> ((Spell) e).duration()),
                markdown(TEXT, "Text", e -> ((Spell) e).text()),
                relation(LISTS, "Spell lists", CatalogArea.SPELL_LIST, e -> Set.of())),
                v -> new Spell(v.id(), v.text(NAME), v.clearance(), set(v, PUBLICATIONS), v.text("axiom"),
                        v.get("requiredSkills"), v.text("castingTime"), v.<DifficultyNumber>get("dn"), v.text("range"),
                        v.text("duration"), v.text(TEXT), v.slugSeed()));
    }

    private static Category miracle() {
        return new Category(props(casting(e -> ((Miracle) e).axiom(), e -> ((Miracle) e).requiredSkills(),
                        e -> ((Miracle) e).castingTime(), e -> ((Miracle) e).dn(), e -> ((Miracle) e).range(),
                        e -> ((Miracle) e).duration()),
                markdown(TEXT, "Text", e -> ((Miracle) e).text()),
                relation(LISTS, "Miracle lists", CatalogArea.MIRACLE_LIST, e -> Set.of())),
                v -> new Miracle(v.id(), v.text(NAME), v.clearance(), set(v, PUBLICATIONS), v.text("axiom"),
                        v.get("requiredSkills"), v.text("castingTime"), v.<DifficultyNumber>get("dn"), v.text("range"),
                        v.text("duration"), v.text(TEXT), v.slugSeed()));
    }

    private static Category power() {
        return new Category(props(casting(e -> ((Power) e).axiom(), e -> ((Power) e).requiredSkills(),
                        e -> ((Power) e).castingTime(), e -> ((Power) e).dn(), e -> ((Power) e).range(),
                        e -> ((Power) e).duration()),
                markdown(TEXT, "Text", e -> ((Power) e).text()),
                markdown("enhancements", "Enhancements", e -> ((Power) e).enhancements()),
                markdown("limitations", "Limitations", e -> ((Power) e).limitations()),
                relation(LISTS, "Power lists", CatalogArea.POWER_LIST, e -> Set.of())),
                v -> new Power(v.id(), v.text(NAME), v.clearance(), set(v, PUBLICATIONS), v.text("axiom"),
                        v.get("requiredSkills"), v.text("castingTime"), v.<DifficultyNumber>get("dn"), v.text("range"),
                        v.text("duration"), v.text(TEXT), v.text("enhancements"), v.text("limitations"), v.slugSeed()));
    }

    private static List<Prop> list(Prop members, Function<CatalogEntry, Object> unlocking,
                                   Function<CatalogEntry, Object> text, Function<CatalogEntry, Object> notes,
                                   Function<CatalogEntry, Object> disableIf) {
        return props(common(true), cosms(), unlockingPerks(unlocking), markdown(TEXT, "Text", text),
                markdown("notes", "Notes", notes), text("disableIf", "Disable if", disableIf), members);
    }

    private static Category spellList() {
        return new Category(list(relation("spells", "Spells", CatalogArea.SPELL, e -> ((SpellList) e).spells()),
                e -> ((SpellList) e).unlockingPerks(), e -> ((SpellList) e).text(),
                e -> ((SpellList) e).notes(), e -> ((SpellList) e).disableIf()),
                v -> new SpellList(v.id(), v.text(NAME), v.clearance(), set(v, PUBLICATIONS), set(v, COSMS),
                        set(v, UNLOCKING_PERKS), v.kept(SpellList.class, SpellList::spells, List.of()), v.text(TEXT),
                        v.text("notes"), v.text("disableIf"), v.slugSeed()));
    }

    private static Category miracleList() {
        return new Category(list(relation("miracles", "Miracles", CatalogArea.MIRACLE, e -> ((MiracleList) e).miracles()),
                e -> ((MiracleList) e).unlockingPerks(), e -> ((MiracleList) e).text(),
                e -> ((MiracleList) e).notes(), e -> ((MiracleList) e).disableIf()),
                v -> new MiracleList(v.id(), v.text(NAME), v.clearance(), set(v, PUBLICATIONS), set(v, COSMS),
                        set(v, UNLOCKING_PERKS), v.kept(MiracleList.class, MiracleList::miracles, List.of()), v.text(TEXT),
                        v.text("notes"), v.text("disableIf"), v.slugSeed()));
    }

    private static Category powerList() {
        return new Category(list(relation("powers", "Powers", CatalogArea.POWER, e -> ((PowerList) e).powers()),
                e -> ((PowerList) e).unlockingPerks(), e -> ((PowerList) e).text(),
                e -> ((PowerList) e).notes(), e -> ((PowerList) e).disableIf()),
                v -> new PowerList(v.id(), v.text(NAME), v.clearance(), set(v, PUBLICATIONS), set(v, COSMS),
                        set(v, UNLOCKING_PERKS), v.kept(PowerList.class, PowerList::powers, List.of()), v.text(TEXT),
                        v.text("notes"), v.text("disableIf"), v.slugSeed()));
    }

    private static Category item() {
        return new Category(props(common(true), text("type", "Type", e -> ((Item) e).type()), cosms(),
                text("axiomTech", "Tech axiom", e -> ((Item) e).axiomTech()),
                text("axiomMagic", "Magic axiom", e -> ((Item) e).axiomMagic()),
                prop("price", "Price", EditorialCodecs.price(),
                        e -> new EditorialCodecs.PriceValue(((Item) e).priceMoney(), ((Item) e).priceInfluence())),
                text("bonus", "Bonus / damage", e -> ((Item) e).bonus()),
                text("ammo", "Ammo", e -> ((Item) e).ammo()), text("range", "Range", e -> ((Item) e).range()),
                markdown("features", "Features", e -> ((Item) e).features()),
                markdown("additionalFeatures", "Additional features", e -> ((Item) e).additionalFeatures()),
                markdown(TEXT, "Text", e -> ((Item) e).text())),
                v -> {
                    var price = v.<EditorialCodecs.PriceValue>get("price");
                    return new Item(v.id(), v.text(NAME), v.clearance(), set(v, PUBLICATIONS), v.text("type"), set(v, COSMS),
                            v.text("axiomTech"), v.text("axiomMagic"), price == null ? null : price.money(),
                            price == null ? null : price.influence(), v.text("bonus"), v.text("ammo"),
                            v.text("range"), v.text("features"), v.text("additionalFeatures"), v.text(TEXT), v.slugSeed());
                });
    }

    private static Category vehicle() {
        return new Category(props(common(true), text("type", "Type", e -> ((Vehicle) e).type()), cosms(),
                text("axiomTech", "Tech axiom", e -> ((Vehicle) e).axiomTech()),
                prop("unique", "Unique", EditorialCodecs.bool(), e -> ((Vehicle) e).unique()),
                text("speed", "Top speed", e -> ((Vehicle) e).speed()),
                text("speedValue", "Speed value", e -> ((Vehicle) e).speedValue()),
                text("speedMod", "Speed modifier", e -> ((Vehicle) e).speedMod()),
                text("size", "Size", e -> ((Vehicle) e).size()),
                text("passengers", "Passengers", e -> ((Vehicle) e).passengers()),
                text("maneuverRating", "Maneuver rating", e -> ((Vehicle) e).maneuverRating()),
                text("wounds", "Wounds", e -> ((Vehicle) e).wounds()), text("tough", "Toughness", e -> ((Vehicle) e).tough()),
                prop("price", "Price", EditorialCodecs.price(),
                        e -> new EditorialCodecs.PriceValue(((Vehicle) e).priceMoney(), ((Vehicle) e).priceInfluence())),
                new Prop("weaponry", "Weaponry", EditorialCodecs.weapons(), false, Access.ALWAYS, CatalogArea.ITEM.slug(),
                        e -> ((Vehicle) e).weaponry()),
                markdown(TEXT, "Text", e -> ((Vehicle) e).text())),
                EditorialFields::buildVehicle);
    }

    private static Vehicle buildVehicle(Values v) {
        var price = v.<EditorialCodecs.PriceValue>get("price");
        return new Vehicle(v.id(), v.text(NAME), v.clearance(), set(v, PUBLICATIONS), v.text("type"), set(v, COSMS),
                v.text("axiomTech"), v.flag("unique"), v.text("speed"), v.text("speedValue"), v.text("speedMod"),
                v.text("size"), v.text("passengers"), v.text("maneuverRating"), v.text("wounds"), v.text("tough"),
                price == null ? null : price.money(), price == null ? null : price.influence(),
                v.<List<VehicleWeapon>>get("weaponry"), v.text(TEXT), v.slugSeed());
    }

    private static Category shard() {
        return new Category(props(common(true), cosms(),
                text("possibilities", "Possibilities", e -> ((Shard) e).possibilities()),
                text("tappingDifficulty", "Tapping difficulty", e -> ((Shard) e).tappingDifficulty()),
                markdown("purpose", "Purpose", e -> ((Shard) e).purpose()), markdown(TEXT, "Text", e -> ((Shard) e).text()),
                markdown("powers", "Powers", e -> ((Shard) e).powers()),
                markdown("restrictions", "Restrictions", e -> ((Shard) e).restrictions())),
                v -> new Shard(v.id(), v.text(NAME), v.clearance(), set(v, PUBLICATIONS), set(v, COSMS),
                        v.text("possibilities"), v.text("tappingDifficulty"), v.text("purpose"), v.text(TEXT),
                        v.text("powers"), v.text("restrictions"), v.slugSeed()));
    }

    private static Category faction() {
        List<Prop> props = new ArrayList<>(common(true));
        props.add(1, new Prop(SLUG, "Slug", EditorialCodecs.text(Kind.TEXT), true, Access.CREATE_ONLY, null,
                e -> ((Faction) e).slug()));
        props = props(props,
                new Prop(COSM, "Cosm", EditorialCodecs.key(), true, Access.CREATE_ONLY, CatalogArea.COSM.slug(),
                        e -> ((Faction) e).cosm()),
                text(SYSTEM_NAME, "System name", e -> ((Faction) e).systemName()),
                markdown(TEXT, "Description", e -> ((Faction) e).text()),
                prop("logo", "Logo", EditorialCodecs.image(), e -> ((Faction) e).logo()),
                prop(FAVICON, "Favicon", EditorialCodecs.image(), e -> ((Faction) e).favicon()),
                prop("icon", "Icon", EditorialCodecs.image(), e -> ((Faction) e).icon()));
        return new Category(props, v -> new Faction(v.id(), v.text(SLUG), v.text(NAME), v.clearance(),
                set(v, PUBLICATIONS), v.text(COSM), v.text(SYSTEM_NAME), v.text(TEXT), v.get("logo"), v.get(FAVICON),
                v.get("icon")),
                Map.of(PUBLICATIONS, Set.of(OwnedProducts.FREE_TIER), COSM, Faction.DEFAULT_COSM),
                EditorialFields::factionRules);
    }

    /** The slug rule and the lengths of the DCIS, so that it can take over every faction (ADR-043). */
    private static void factionRules(Map<String, Object> values, List<Issue> issues) {
        if (values.get(SLUG) instanceof String slug && !FactionSlug.isValid(slug)) {
            issues.add(issue(SLUG, "format", "Use 2 to 63 lowercase letters, digits, and hyphens, and start with a letter."
                    + " The slug must not be \"new\" or have the form of a UUID."));
        }
        length(NAME, MAX_FACTION_NAME, values, issues);
        length(SYSTEM_NAME, MAX_FACTION_NAME, values, issues);
        length(TEXT, MAX_FACTION_TEXT, values, issues);
    }

    private static void length(String key, int max, Map<String, Object> values, List<Issue> issues) {
        if (values.get(key) instanceof String text && text.length() > max) {
            issues.add(issue(key, "length", "Use at most " + max + " characters."));
        }
    }

    private static Category threat() {
        return new Category(props(common(true), cosms(),
                prop("unique", "Unique", EditorialCodecs.bool(), e -> ((Threat) e).unique()),
                text("subName", "Subtitle", e -> ((Threat) e).subName()), markdown("quote", "Quote", e -> ((Threat) e).quote()),
                markdown(TEXT, "Text", e -> ((Threat) e).text()),
                text("charisma", "Charisma", e -> ((Threat) e).charisma()),
                text("dexterity", "Dexterity", e -> ((Threat) e).dexterity()), text("mind", "Mind", e -> ((Threat) e).mind()),
                text("spirit", "Spirit", e -> ((Threat) e).spirit()),
                text("strength", "Strength", e -> ((Threat) e).strength()),
                prop("skills", "Skills", EditorialCodecs.rows(leaf("skill", "Skill", Kind.TEXT, true),
                        leaf("value", "Value", Kind.TEXT, true), true), e -> ((Threat) e).skills()),
                text("moveWalk", "Move (walk)", e -> ((Threat) e).moveWalk()),
                text("moveFly", "Move (fly)", e -> ((Threat) e).moveFly()),
                text("moveSwim", "Move (swim)", e -> ((Threat) e).moveSwim()),
                text("tough", "Toughness", e -> ((Threat) e).tough()), text("shock", "Shock", e -> ((Threat) e).shock()),
                text("wounds", "Wounds", e -> ((Threat) e).wounds()),
                prop("equipment", "Equipment", EditorialCodecs.textList(), e -> ((Threat) e).equipment()),
                prop("perks", "Perks", EditorialCodecs.textList(), e -> ((Threat) e).perks()),
                text("possibilities", "Possibilities", e -> ((Threat) e).possibilities()),
                prop("specialAbilities", "Special abilities", EditorialCodecs.rows(leaf("name", "Name", Kind.TEXT, true),
                        leaf(TEXT, "Text", Kind.MARKDOWN, true), false), e -> ((Threat) e).specialAbilities())),
                EditorialFields::buildThreat);
    }

    private static Threat buildThreat(Values v) {
        return new Threat(v.id(), v.text(NAME), v.clearance(), set(v, PUBLICATIONS), set(v, COSMS), v.flag("unique"),
                v.text("subName"), v.text("quote"), v.text(TEXT), v.text("charisma"), v.text("dexterity"), v.text("mind"),
                v.text("spirit"), v.text("strength"), v.get("skills"), v.text("moveWalk"), v.text("moveFly"),
                v.text("moveSwim"), v.text("tough"), v.text("shock"), v.text("wounds"), v.get("equipment"), v.get("perks"),
                v.text("possibilities"), v.get("specialAbilities"), v.slugSeed());
    }

    private static Category publication() {
        return new Category(List.of(
                new Prop(CODEX_ID, "Codex ID", EditorialCodecs.text(Kind.TEXT), true, Access.CREATE_ONLY, null,
                        e -> ((Publication) e).codexId()),
                new Prop(NAME, "Title", EditorialCodecs.text(Kind.TEXT), true, Access.ALWAYS, null, CatalogEntry::name),
                text("thirdParty", "Publisher / line", e -> ((Publication) e).thirdParty()),
                new Prop("primaryProductId", "Primary storefront product ID", EditorialCodecs.integer(true), false,
                        Access.CHIEF, null, e -> ((Publication) e).primaryProductId()),
                new Prop("productIds", "Storefront product IDs", EditorialCodecs.numbers(), false, Access.CHIEF, null,
                        e -> ((Publication) e).productIds())),
                v -> new Publication(v.id(), v.text(CODEX_ID), v.text(NAME), v.<Integer>get("primaryProductId"),
                        v.text("thirdParty"), v.get("productIds")));
    }

    private static Category tag() {
        return new Category(props(common(false), new Prop("parent", "Parent tag", EditorialCodecs.reference(), false,
                        Access.ALWAYS, CatalogArea.TAG.slug(), e -> ((Tag) e).parent())),
                v -> new Tag(v.id(), v.text(NAME), v.clearance(), v.get("parent"), v.slugSeed()));
    }
}
