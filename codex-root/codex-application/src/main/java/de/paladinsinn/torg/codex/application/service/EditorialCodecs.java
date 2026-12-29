/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Issue;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Kind;
import de.paladinsinn.torg.codex.domain.catalog.PriceFormat;
import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.core.domain.rules.DifficultyNumber;
import de.paladinsinn.torg.codex.domain.model.VehicleWeapon;
import de.paladinsinn.torg.codex.domain.model.ImageReference;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;

/**
 * Typed conversions between domain values and editorial values of the field descriptors. Editorial values are
 * JSON-compatible: text, whole numbers, booleans, lists and objects. Parsing never echoes submitted source in a
 * diagnostic; an invalid value yields {@link #INVALID} plus an issue.
 */
final class EditorialCodecs {
    /** Marker of an unparsable value; the saved value is kept and an issue was reported. */
    static final Object INVALID = new Object();

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) requires a declared private constructor in a utility class.
    private EditorialCodecs() {
    }

    /**
     * Conversion of one field's values.
     */
    interface Codec {
        /** Kind of the descriptor. */
        Kind kind();

        /** Whether the descriptor is repeated. */
        default boolean repeated() {
            return false;
        }

        /** Nested descriptors of record values. */
        default List<Field> children() {
            return List.of();
        }

        /** Domain value of a field that was never set. */
        Object empty();

        /** Editorial representation of a domain value. */
        Object render(Object value);

        /** Domain value of an editorial value, or {@link #INVALID} after adding an issue. */
        Object parse(String key, Object value, List<Issue> issues);

        /** Whether two domain values are equivalent, so a submission of {@code proposed} is no change. */
        default boolean same(Object proposed, Object saved) {
            return Objects.equals(render(proposed), render(saved));
        }

        /** Whether the domain value counts as missing for a required field. */
        default boolean missing(Object value) {
            Object rendered = render(value);
            return rendered == null || rendered instanceof Collection<?> items && items.isEmpty();
        }

        /** Adds the text fragments of a domain value that may carry Codex markup, keyed by field path. */
        default void texts(String key, Object value, Map<String, String> texts) {
        }

        /** Plain preview text of a domain value. */
        default String plain(Object value) {
            Object rendered = render(value);
            return rendered == null ? "" : String.valueOf(rendered);
        }
    }

    static Issue issue(String key, String code, String message) {
        return new Issue(key, code, message);
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    static Field leaf(String key, String label, Kind kind, boolean required) {
        return new Field(key, label, kind, required, true, false, List.of(), List.of(), null, false);
    }

    /** Single-line or Markdown text. */
    static Codec text(Kind kind) {
        return new Codec() {
            @Override
            public Kind kind() {
                return kind;
            }

            @Override
            public Object empty() {
                return null;
            }

            @Override
            public Object render(Object value) {
                return value;
            }

            @Override
            public Object parse(String key, Object value, List<Issue> issues) {
                if (value != null && !(value instanceof String)) {
                    issues.add(issue(key, "type", "Expected text."));
                    return INVALID;
                }
                return value;
            }

            @Override
            public boolean same(Object proposed, Object saved) {
                return Objects.equals(blankToNull((String) proposed), blankToNull((String) saved));
            }

            @Override
            public boolean missing(Object value) {
                return blankToNull((String) value) == null;
            }

            @Override
            public void texts(String key, Object value, Map<String, String> texts) {
                texts.put(key, (String) value);
            }
        };
    }

    /** A whole number; {@code zeroIsEmpty} maps the stored {@code 0} of optional storefront IDs to no value. */
    static Codec integer(boolean zeroIsEmpty) {
        return new Codec() {
            @Override
            public Kind kind() {
                return Kind.INTEGER;
            }

            @Override
            public Object empty() {
                return zeroIsEmpty ? 0 : null;
            }

            @Override
            public Object render(Object value) {
                return zeroIsEmpty && Integer.valueOf(0).equals(value) ? null : value;
            }

            @Override
            public Object parse(String key, Object value, List<Issue> issues) {
                Object parsed = wholeNumber(key, value, issues);
                if (parsed == null) {
                    return empty();
                }
                if (parsed != INVALID && zeroIsEmpty && (Integer) parsed < 0) {
                    issues.add(issue(key, "range", "Expected a positive number."));
                    return INVALID;
                }
                return parsed;
            }
        };
    }

    private static Object wholeNumber(String key, Object value, List<Issue> issues) {
        if (value == null || value instanceof String blank && blank.isBlank()) {
            return null;
        }
        try {
            if (value instanceof Number number && number.doubleValue() == number.intValue()) {
                return number.intValue();
            }
            if (value instanceof String digits) {
                return Integer.valueOf(digits.strip());
            }
        } catch (NumberFormatException invalid) {
            // reported below
        }
        issues.add(issue(key, "type", "Expected a whole number."));
        return INVALID;
    }

    private static Object wholeLong(String key, Object value, List<Issue> issues) {
        if (value == null || value instanceof String blank && blank.isBlank()) {
            return null;
        }
        try {
            if (value instanceof Number number && number.doubleValue() == number.longValue()) {
                return number.longValue();
            }
            if (value instanceof String digits) {
                return Long.valueOf(digits.strip());
            }
        } catch (NumberFormatException invalid) {
            // reported below
        }
        issues.add(issue(key, "type", "Expected a whole number."));
        return INVALID;
    }

    /** A boolean; browser forms submit the hidden fallback and the checked value, the last one wins. */
    static Codec bool() {
        return new Codec() {
            @Override
            public Kind kind() {
                return Kind.BOOLEAN;
            }

            @Override
            public Object empty() {
                return false;
            }

            @Override
            public Object render(Object value) {
                return value;
            }

            @Override
            public Object parse(String key, Object value, List<Issue> issues) {
                if (value instanceof Boolean flag) {
                    return flag;
                }
                if ("true".equals(value) || "false".equals(value)) {
                    return Boolean.valueOf((String) value);
                }
                issues.add(issue(key, "type", "Expected true or false."));
                return INVALID;
            }

            @Override
            public String plain(Object value) {
                return Boolean.TRUE.equals(value) ? "Yes" : "No";
            }
        };
    }

    /** The clearance level by its full name. */
    static Codec clearance() {
        return new Codec() {
            @Override
            public Kind kind() {
                return Kind.ENUM;
            }

            @Override
            public Object empty() {
                return null;
            }

            @Override
            public Object render(Object value) {
                return value == null ? null : ((ClearanceLevel) value).getFullName();
            }

            @Override
            public Object parse(String key, Object value, List<Issue> issues) {
                if (value == null || value instanceof String blank && blank.isBlank()) {
                    return null;
                }
                for (ClearanceLevel level : ClearanceLevel.values()) {
                    if (level.getFullName().equals(value)) {
                        return level;
                    }
                }
                issues.add(issue(key, "choice", "Choose one of the listed clearance levels."));
                return INVALID;
            }
        };
    }

    static List<String> clearanceChoices() {
        return Arrays.stream(ClearanceLevel.values()).map(ClearanceLevel::getFullName).toList();
    }

    /** An unordered set of identifiers such as publication Codex IDs or cosm slugs, rendered sorted. */
    static Codec keys(Kind kind) {
        return new Codec() {
            @Override
            public Kind kind() {
                return kind;
            }

            @Override
            public boolean repeated() {
                return true;
            }

            @Override
            public Object empty() {
                return Set.of();
            }

            @Override
            @SuppressWarnings("unchecked")
            public Object render(Object value) {
                return value == null ? List.of() : List.copyOf(new TreeSet<>((Collection<String>) value));
            }

            @Override
            public Object parse(String key, Object value, List<Issue> issues) {
                List<String> items = strings(key, value, issues);
                return items == null ? INVALID : Set.copyOf(new LinkedHashSet<>(items));
            }

            @Override
            public void texts(String key, Object value, Map<String, String> texts) {
                if (kind == Kind.TEXT) {
                    ((Collection<?>) value).forEach(item -> texts.put(key + "." + item, (String) item));
                }
            }

            @Override
            public String plain(Object value) {
                return String.join(", ", (List<String>) render(value));
            }
        };
    }

    /** An ordered list of text values. */
    static Codec textList() {
        return new Codec() {
            @Override
            public Kind kind() {
                return Kind.TEXT;
            }

            @Override
            public boolean repeated() {
                return true;
            }

            @Override
            public Object empty() {
                return List.of();
            }

            @Override
            public Object render(Object value) {
                return value == null ? List.of() : List.copyOf((Collection<?>) value);
            }

            @Override
            public Object parse(String key, Object value, List<Issue> issues) {
                List<String> items = strings(key, value, issues);
                return items == null ? INVALID : List.copyOf(items);
            }

            @Override
            public void texts(String key, Object value, Map<String, String> texts) {
                List<?> items = (List<?>) render(value);
                for (int i = 0; i < items.size(); i++) {
                    texts.put(key + "." + i, (String) items.get(i));
                }
            }

            @Override
            @SuppressWarnings("unchecked")
            public String plain(Object value) {
                return String.join(", ", (List<String>) render(value));
            }
        };
    }

    /** An unordered set of whole numbers such as storefront product IDs, rendered sorted. */
    static Codec numbers() {
        return new Codec() {
            @Override
            public Kind kind() {
                return Kind.INTEGER;
            }

            @Override
            public boolean repeated() {
                return true;
            }

            @Override
            public Object empty() {
                return Set.of();
            }

            @Override
            @SuppressWarnings("unchecked")
            public Object render(Object value) {
                return value == null ? List.of() : List.copyOf(new TreeSet<>((Collection<Integer>) value));
            }

            @Override
            public Object parse(String key, Object value, List<Issue> issues) {
                if (!(value instanceof List<?> list)) {
                    issues.add(issue(key, "type", "Expected a list of whole numbers."));
                    return INVALID;
                }
                Set<Integer> numbers = new LinkedHashSet<>();
                for (Object item : list) {
                    Object number = wholeNumber(key, item, issues);
                    if (number == INVALID) {
                        return INVALID;
                    }
                    if (number != null) {
                        numbers.add((Integer) number);
                    }
                }
                return Set.copyOf(numbers);
            }
        };
    }

    private static List<String> strings(String key, Object value, List<Issue> issues) {
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> list) || !list.stream().allMatch(item -> item == null || item instanceof String)) {
            issues.add(issue(key, "type", "Expected a list of text values."));
            return null;
        }
        return list.stream().map(item -> blankToNull((String) item)).filter(Objects::nonNull).map(String::strip)
                .distinct().toList();
    }

    /** Orders the rows by the text of their names, so a key needs no natural order of its own. */
    private static Map<Object, Object> byName(Map<?, ?> source) {
        Map<Object, Object> ordered = new TreeMap<>(Comparator.comparing(String::valueOf));
        ordered.putAll(source);
        return ordered;
    }

    /** A map rendered as repeated rows with a name column and a value column. */
    static Codec rows(Field name, Field value, boolean sorted) {
        boolean numeric = value.kind() == Kind.INTEGER;
        return new Codec() {
            @Override
            public Kind kind() {
                return Kind.RECORD;
            }

            @Override
            public boolean repeated() {
                return true;
            }

            @Override
            public List<Field> children() {
                return List.of(name, value);
            }

            @Override
            public Object empty() {
                return Map.of();
            }

            @Override
            public Object render(Object map) {
                List<Map<String, Object>> rows = new ArrayList<>();
                Map<?, ?> source = map == null ? Map.of() : (Map<?, ?>) map;
                (sorted ? byName(source) : source).forEach((key, item) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put(name.key(), key);
                    row.put(value.key(), item);
                    rows.add(row);
                });
                return rows;
            }

            @Override
            public Object parse(String key, Object raw, List<Issue> issues) {
                if (raw == null) {
                    return Map.of();
                }
                if (!(raw instanceof List<?> list)) {
                    issues.add(issue(key, "type", "Expected a list of rows."));
                    return INVALID;
                }
                Map<String, Object> map = new LinkedHashMap<>();
                for (Object item : list) {
                    if (!(item instanceof Map<?, ?> row) || !Set.of(name.key(), value.key()).equals(row.keySet())
                            || !(row.get(name.key()) instanceof String label) || label.isBlank()) {
                        issues.add(issue(key, "type", "Each row needs a " + name.label().toLowerCase(java.util.Locale.ROOT)
                                + " and a " + value.label().toLowerCase(java.util.Locale.ROOT) + "."));
                        return INVALID;
                    }
                    Object cell = numeric ? wholeNumber(key, row.get(value.key()), issues) : row.get(value.key());
                    if (cell == INVALID || cell == null || !numeric && !(cell instanceof String)) {
                        if (cell != INVALID) {
                            issues.add(issue(key, "type", "Each row needs a valid " + value.label()
                                    .toLowerCase(java.util.Locale.ROOT) + "."));
                        }
                        return INVALID;
                    }
                    if (map.put(label.strip(), cell) != null) {
                        issues.add(issue(key, "duplicate", "A row is listed more than once."));
                        return INVALID;
                    }
                }
                return map;
            }

            @Override
            public void texts(String key, Object map, Map<String, String> texts) {
                ((Map<?, ?>) map).forEach((label, cell) -> {
                    texts.put(key + "." + label, (String) label);
                    if (cell instanceof String text) {
                        texts.put(key + "." + label + "." + value.key(), text);
                    }
                });
            }

            @Override
            public String plain(Object map) {
                List<String> parts = new ArrayList<>();
                ((Map<?, ?>) map).forEach((label, cell) -> parts.add(label + " " + cell));
                return String.join(", ", parts);
            }
        };
    }

    /** The difficulty number of spells, miracles and powers. */
    static Codec difficulty() {
        Field level = leaf("level", "Level", Kind.TEXT, false);
        Field text = leaf("text", "Text", Kind.TEXT, false);
        return new Codec() {
            @Override
            public Kind kind() {
                return Kind.RECORD;
            }

            @Override
            public List<Field> children() {
                return List.of(level, text);
            }

            @Override
            public Object empty() {
                return null;
            }

            @Override
            public Object render(Object value) {
                if (value == null) {
                    return null;
                }
                DifficultyNumber dn = (DifficultyNumber) value;
                Map<String, Object> map = new LinkedHashMap<>();
                map.put(level.key(), dn.level());
                map.put(text.key(), dn.text());
                return map;
            }

            @Override
            public Object parse(String key, Object value, List<Issue> issues) {
                if (value == null) {
                    return null;
                }
                if (!(value instanceof Map<?, ?> map) || !Set.of(level.key(), text.key()).containsAll(map.keySet())
                        || !map.values().stream().allMatch(item -> item == null || item instanceof String)) {
                    issues.add(issue(key, "type", "Expected a difficulty with level and text."));
                    return INVALID;
                }
                String parsedLevel = blankToNull((String) map.get(level.key()));
                String parsedText = blankToNull((String) map.get(text.key()));
                return parsedLevel == null && parsedText == null ? null : new DifficultyNumber(parsedLevel, parsedText);
            }

            @Override
            public boolean same(Object proposed, Object saved) {
                DifficultyNumber a = (DifficultyNumber) proposed;
                DifficultyNumber b = (DifficultyNumber) saved;
                Function<DifficultyNumber, String> lvl = dn -> dn == null ? null : blankToNull(dn.level());
                Function<DifficultyNumber, String> txt = dn -> dn == null ? null : blankToNull(dn.text());
                return Objects.equals(lvl.apply(a), lvl.apply(b)) && Objects.equals(txt.apply(a), txt.apply(b));
            }

            @Override
            public void texts(String key, Object value, Map<String, String> texts) {
                DifficultyNumber dn = (DifficultyNumber) value;
                texts.put(key + "." + level.key(), dn == null ? null : dn.level());
                texts.put(key + "." + text.key(), dn == null ? null : dn.text());
            }

            @Override
            public String plain(Object value) {
                DifficultyNumber dn = (DifficultyNumber) value;
                return dn == null ? "" : Objects.requireNonNullElse(dn.text() != null ? dn.text() : dn.level(), "");
            }
        };
    }

    /**
     * Carrier of the {@link #price()} codec's two children; used only within the editorial field framework.
     *
     * @param money money value of the price.
     * @param influence wealth-level/influence value of the price.
     */
    record PriceValue(Long money, Integer influence) {
    }

    /** The money and influence (wealth-level) parts of an item's or vehicle's price. */
    static Codec price() {
        Field money = leaf("money", "Money", Kind.INTEGER, false);
        Field influence = leaf("influence", "Influence", Kind.INTEGER, false);
        return new Codec() {
            @Override
            public Kind kind() {
                return Kind.RECORD;
            }

            @Override
            public List<Field> children() {
                return List.of(money, influence);
            }

            @Override
            public Object empty() {
                return null;
            }

            @Override
            public Object render(Object value) {
                if (value == null) {
                    return null;
                }
                PriceValue price = (PriceValue) value;
                Map<String, Object> map = new LinkedHashMap<>();
                map.put(money.key(), price.money());
                map.put(influence.key(), price.influence());
                return map;
            }

            @Override
            public Object parse(String key, Object value, List<Issue> issues) {
                if (value == null) {
                    return null;
                }
                if (!(value instanceof Map<?, ?> map) || !Set.of(money.key(), influence.key()).containsAll(map.keySet())) {
                    issues.add(issue(key, "type", "Expected a price with money and influence."));
                    return INVALID;
                }
                Object parsedMoney = wholeLong(key + "." + money.key(), map.get(money.key()), issues);
                Object parsedInfluence = wholeNumber(key + "." + influence.key(), map.get(influence.key()), issues);
                if (parsedMoney == INVALID || parsedInfluence == INVALID) {
                    return INVALID;
                }
                return parsedMoney == null && parsedInfluence == null
                        ? null
                        : new PriceValue((Long) parsedMoney, (Integer) parsedInfluence);
            }

            @Override
            public String plain(Object value) {
                if (value == null) {
                    return "";
                }
                PriceValue price = (PriceValue) value;
                String text = PriceFormat.format(price.money(), price.influence());
                return text == null ? "" : text;
            }
        };
    }

    /** Weapons mounted on a vehicle, referencing items by UUID. */
    static Codec weapons() {
        Field weapon = new Field("weapon", "Weapon", Kind.REFERENCE, true, true, false, List.of(), List.of(), "items",
                false);
        Field ammo = leaf("ammo", "Ammo", Kind.TEXT, false);
        Field amount = leaf("amount", "Amount", Kind.TEXT, false);
        return new Codec() {
            @Override
            public Kind kind() {
                return Kind.RECORD;
            }

            @Override
            public boolean repeated() {
                return true;
            }

            @Override
            public List<Field> children() {
                return List.of(weapon, ammo, amount);
            }

            @Override
            public Object empty() {
                return List.of();
            }

            @Override
            public Object render(Object value) {
                List<Map<String, Object>> rows = new ArrayList<>();
                for (Object item : value == null ? List.of() : (List<?>) value) {
                    VehicleWeapon mounted = (VehicleWeapon) item;
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put(weapon.key(), mounted.weaponId() == null ? null : mounted.weaponId().toString());
                    row.put(ammo.key(), mounted.ammo());
                    row.put(amount.key(), mounted.amount());
                    rows.add(row);
                }
                return rows;
            }

            @Override
            public Object parse(String key, Object value, List<Issue> issues) {
                if (value == null) {
                    return List.of();
                }
                if (!(value instanceof List<?> list)) {
                    issues.add(issue(key, "type", "Expected a list of weapons."));
                    return INVALID;
                }
                List<VehicleWeapon> mounted = new ArrayList<>();
                for (Object item : list) {
                    if (!(item instanceof Map<?, ?> row) || !Set.of(weapon.key(), ammo.key(), amount.key())
                            .containsAll(row.keySet()) || !(row.get(weapon.key()) instanceof String id)) {
                        issues.add(issue(key, "type", "Each weapon needs an item."));
                        return INVALID;
                    }
                    try {
                        mounted.add(new VehicleWeapon(UUID.fromString(id.strip()), optional(row.get(ammo.key())),
                                optional(row.get(amount.key()))));
                    } catch (IllegalArgumentException invalid) {
                        issues.add(issue(key, "type", "Each weapon needs an item UUID."));
                        return INVALID;
                    }
                }
                return List.copyOf(mounted);
            }

            @Override
            public void texts(String key, Object value, Map<String, String> texts) {
                List<?> items = (List<?>) value;
                for (int i = 0; i < items.size(); i++) {
                    VehicleWeapon mounted = (VehicleWeapon) items.get(i);
                    texts.put(key + "." + i + "." + ammo.key(), mounted.ammo());
                    texts.put(key + "." + i + "." + amount.key(), mounted.amount());
                }
            }
        };
    }

    private static String optional(Object value) {
        return value instanceof String text ? blankToNull(text) : null;
    }

    /** A single stable reference key, such as the slug of the cosm of a faction. */
    static Codec key() {
        return new Codec() {
            @Override
            public Kind kind() {
                return Kind.REFERENCE;
            }

            @Override
            public Object empty() {
                return null;
            }

            @Override
            public Object render(Object value) {
                return value;
            }

            @Override
            public Object parse(String key, Object value, List<Issue> issues) {
                if (value == null || value instanceof String blank && blank.isBlank()) {
                    return null;
                }
                if (value instanceof String text) {
                    return text.strip();
                }
                issues.add(issue(key, "type", "Expected a reference key."));
                return INVALID;
            }
        };
    }

    /** The address of an image of the shared image function (ADR-042), stored as its id. */
    static Codec image() {
        return new Codec() {
            @Override
            public Kind kind() {
                return Kind.IMAGE;
            }

            @Override
            public Object empty() {
                return null;
            }

            @Override
            public Object render(Object value) {
                return ImageReference.address((UUID) value);
            }

            @Override
            public Object parse(String key, Object value, List<Issue> issues) {
                if (value == null || value instanceof String blank && blank.isBlank()) {
                    return null;
                }
                Optional<UUID> image = ImageReference.parse(String.valueOf(value).strip());
                if (image.isEmpty()) {
                    issues.add(issue(key, "type", "Expected the address /images/<uuid> of an uploaded image."));
                    return INVALID;
                }
                return image.get();
            }
        };
    }

    /** A single record UUID such as a tag's parent. */
    static Codec reference() {
        return new Codec() {
            @Override
            public Kind kind() {
                return Kind.REFERENCE;
            }

            @Override
            public Object empty() {
                return null;
            }

            @Override
            public Object render(Object value) {
                return value == null ? null : value.toString();
            }

            @Override
            public Object parse(String key, Object value, List<Issue> issues) {
                if (value == null || value instanceof String blank && blank.isBlank()) {
                    return null;
                }
                try {
                    return UUID.fromString(String.valueOf(value).strip());
                } catch (IllegalArgumentException invalid) {
                    issues.add(issue(key, "type", "Expected a record UUID."));
                    return INVALID;
                }
            }
        };
    }
}
