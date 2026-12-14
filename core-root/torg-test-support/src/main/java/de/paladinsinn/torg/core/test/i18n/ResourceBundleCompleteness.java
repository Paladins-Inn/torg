/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.i18n;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Build-time check of {@code .properties} resource bundles (ADR-044).
 *
 * <p>The base bundle holds the default language (en-GB) and defines the keys. Every <em>complete</em> locale (e.g.
 * {@code de}) must exist and carry exactly the base keys; every <em>partial</em> locale (e.g. {@code fr}, {@code es-ES})
 * is optional, may omit keys (the base value is used) but must not contain unknown keys. English needs no
 * separate bundle because the base bundle is en-GB. For every key present in
 * a locale the set of {@code {n}} placeholders must equal the one of the base value.</p>
 */
public final class ResourceBundleCompleteness {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\d+)}");

    private ResourceBundleCompleteness() {
    }

    /**
     * @param baseName the classpath base name, e.g. {@code i18n/messages}
     * @param complete locales that must carry exactly the base keys
     * @param partial  locales that may omit keys but must not add unknown ones
     * @return human readable problems; empty if the bundles are consistent
     */
    public static List<String> problems(String baseName, List<Locale> complete, List<Locale> partial) {
        var problems = new ArrayList<String>();
        var base = load(baseName + ".properties");
        if (base == null) {
            problems.add(baseName + ".properties: base bundle not found");
            return problems;
        }
        for (var locale : complete) {
            var bundle = loadLocale(baseName, locale);
            if (bundle.isEmpty() && "en".equals(locale.getLanguage())) {
                continue; // the base bundle is en-GB (ADR-044), so there is no separate English bundle
            }
            if (bundle.isEmpty()) {
                problems.add(baseName + " [" + locale.toLanguageTag() + "]: bundle not found");
                continue;
            }
            var missing = new TreeSet<>(base.keySet());
            missing.removeAll(bundle.keySet());
            missing.forEach(key -> problems.add(
                    baseName + " [" + locale.toLanguageTag() + "]: missing key " + key));
            compare(baseName, locale, base, bundle, problems);
        }
        for (var locale : partial) {
            compare(baseName, locale, base, loadLocale(baseName, locale), problems);
        }
        return problems;
    }

    private static void compare(String baseName, Locale locale, Map<String, String> base,
                                Map<String, String> bundle, List<String> problems) {
        for (var entry : bundle.entrySet()) {
            var baseValue = base.get(entry.getKey());
            if (baseValue == null) {
                problems.add(baseName + " [" + locale.toLanguageTag() + "]: unknown key " + entry.getKey());
            } else if (!placeholders(baseValue).equals(placeholders(entry.getValue()))) {
                problems.add(baseName + " [" + locale.toLanguageTag() + "]: placeholders of " + entry.getKey()
                        + " differ from the base bundle " + placeholders(baseValue) + " vs "
                        + placeholders(entry.getValue()));
            }
        }
    }

    private static TreeSet<Integer> placeholders(String value) {
        var indexes = new TreeSet<Integer>();
        var matcher = PLACEHOLDER.matcher(value);
        while (matcher.find()) {
            indexes.add(Integer.parseInt(matcher.group(1)));
        }
        return indexes;
    }

    /** Merges {@code base_lang.properties} and {@code base_lang_COUNTRY.properties}, the latter taking precedence. */
    private static Map<String, String> loadLocale(String baseName, Locale locale) {
        var merged = new TreeMap<String, String>();
        var language = baseName + "_" + locale.getLanguage();
        var languageBundle = load(language + ".properties");
        if (languageBundle != null) {
            merged.putAll(languageBundle);
        }
        if (!locale.getCountry().isEmpty()) {
            var countryBundle = load(language + "_" + locale.getCountry() + ".properties");
            if (countryBundle != null) {
                merged.putAll(countryBundle);
            }
        }
        return merged;
    }

    private static Map<String, String> load(String resource) {
        InputStream stream = Thread.currentThread().getContextClassLoader().getResourceAsStream(resource);
        if (stream == null) {
            return null;
        }
        try (InputStream in = stream) {
            var properties = new Properties();
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            var map = new TreeMap<String, String>();
            properties.forEach((key, value) -> map.put(key.toString(), value.toString()));
            return map;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read resource bundle " + resource, e);
        }
    }
}
