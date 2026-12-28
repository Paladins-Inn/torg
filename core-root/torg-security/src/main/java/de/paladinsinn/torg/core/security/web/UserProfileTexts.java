/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * The UI texts of the shared profile pages (ADR-044, ADR-064), from the bundles
 * {@value #BUNDLE}{@code [_de|_es|_fr].properties} of {@code torg-security}. A text with arguments uses the patterns
 * of {@link MessageFormat}; an unknown key returns the key itself.
 */
public final class UserProfileTexts {
    /** The base name of the bundles. */
    public static final String BUNDLE = "i18n/torg-user-profile";
    private static final String ROLE = "user-profile.role.";
    private static final String FAMILY = "user-profile.role-family.";
    private static final String FIELD = "user-profile.field.";
    private static final String GROUP = "user-profile.role-group.";

    private final ResourceBundle resources;
    private final Locale locale;

    private UserProfileTexts(final ResourceBundle bundle, final Locale locale) {
        this.resources = bundle;
        this.locale = locale;
    }

    /**
     * @param locale the language of the texts; {@code null} or an unknown language selects English.
     * @return the texts.
     */
    public static UserProfileTexts forLocale(final Locale locale) {
        Locale effective = locale == null ? Locale.ROOT : locale;
        return new UserProfileTexts(ResourceBundle.getBundle(BUNDLE, effective,
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES)), effective);
    }

    /**
     * @return the language of the texts.
     */
    public Locale locale() {
        return locale;
    }

    /**
     * @param key the key.
     * @return {@code true} if the bundles have a text for the key.
     */
    public boolean has(final String key) {
        return key != null && resources.containsKey(key);
    }

    /**
     * @param key  the key.
     * @param args the arguments of the pattern; none for a plain text.
     * @return the text; the key itself if the bundles have no text for it.
     */
    public String text(final String key, final Object... args) {
        String pattern;
        try {
            pattern = resources.getString(key);
        } catch (MissingResourceException e) {
            return key;
        }
        return args.length == 0 ? pattern : new MessageFormat(pattern, locale).format(args);
    }

    /**
     * @param role a role of the catalogue, for example {@code admin} or {@code editors/core-rules}.
     * @return its label: {@code user-profile.role.<role>}, for a scoped role
     *         {@code user-profile.role-family.<family>} with the scope as argument, else the role itself.
     */
    public String role(final String role) {
        return role(role, RoleScopeNames.NONE);
    }

    /**
     * @param role  a role of the catalogue, for example {@code admin} or {@code editor/delphi-council}.
     * @param names the names of the scopes of the application.
     * @return its label like {@link #role(String)}; a scoped role shows the name of the scope if the application names
     *         it, else the scope.
     */
    public String role(final String role, final RoleScopeNames names) {
        if (has(ROLE + role)) {
            return text(ROLE + role);
        }
        int separator = role.indexOf('/');
        if (separator > 0 && has(FAMILY + role.substring(0, separator))) {
            String family = role.substring(0, separator);
            String scope = role.substring(separator + 1);
            return text(FAMILY + family, names.nameOf(family, scope, locale).orElse(scope));
        }
        return role;
    }

    /**
     * @param family a scoped role-group family, for example {@code editors}.
     * @return its label: {@code user-profile.role-group.<family>}, else the family itself.
     */
    public String family(final String family) {
        return has(GROUP + family) ? text(GROUP + family) : family;
    }

    /**
     * @param field the name of a field or of an attribute.
     * @return its label: {@code user-profile.field.<field>}, else the name itself.
     */
    public String field(final String field) {
        return has(FIELD + field) ? text(FIELD + field) : field;
    }
}
