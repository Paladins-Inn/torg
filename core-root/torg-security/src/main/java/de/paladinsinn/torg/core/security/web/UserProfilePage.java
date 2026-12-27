/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeyCreatedView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeyFormView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.DetailView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ErrorView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.FormView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ListView;

import java.util.Objects;

/**
 * The layout hook of the shared profile pages (ADR-064): every full page of {@code torg-security} renders the layout
 * view of the application ({@code torg.security.web.layout-view}) with this model under the name {@value #MODEL}. The
 * template of the application wraps it in its own layout: it declares the parameter {@code page} of this type and
 * calls its layout template with the title {@code page.title()} and, as content, the template
 * {@code torg/user-profile/page.jte} with the parameter {@code page}.
 *
 * @param title the title of the page, already localized.
 * @param kind  the kind of the page.
 * @param view  the view model of the kind.
 * @param t     the texts of the profile pages.
 * @param fieldErrors the errors of a refused form at their fields (A11Y-16); none for a page without errors.
 */
public record UserProfilePage(String title, Kind kind, Object view, UserProfileTexts t,
                              UserProfileFieldErrors fieldErrors) {
    /** The name of the model attribute. */
    public static final String MODEL = "page";

    /** The kinds of the full pages. */
    public enum Kind {
        /** The list of the profiles. */
        LIST,
        /** The detail page of a profile. */
        DETAIL,
        /** The edit form of a profile. */
        FORM,
        /** The form of a new or a changed API key. */
        API_KEY_FORM,
        /** The page that shows a new API key once. */
        API_KEY_CREATED,
        /** An error. */
        ERROR
    }

    /**
     * Validates the page.
     */
    public UserProfilePage {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(view, "view");
        Objects.requireNonNull(t, "t");
        fieldErrors = fieldErrors == null ? UserProfileFieldErrors.none() : fieldErrors;
    }

    /**
     * A page without errors.
     *
     * @param title the title of the page, already localized.
     * @param kind  the kind of the page.
     * @param view  the view model of the kind.
     * @param t     the texts of the profile pages.
     */
    public UserProfilePage(final String title, final Kind kind, final Object view, final UserProfileTexts t) {
        this(title, kind, view, t, null);
    }

    /** @return the view of a {@link Kind#LIST} page. */
    public ListView list() {
        return (ListView) view;
    }

    /** @return the view of a {@link Kind#DETAIL} page. */
    public DetailView detail() {
        return (DetailView) view;
    }

    /** @return the view of a {@link Kind#FORM} page. */
    public FormView form() {
        return (FormView) view;
    }

    /** @return the view of a {@link Kind#API_KEY_FORM} page. */
    public ApiKeyFormView apiKeyForm() {
        return (ApiKeyFormView) view;
    }

    /** @return the view of a {@link Kind#API_KEY_CREATED} page. */
    public ApiKeyCreatedView apiKeyCreated() {
        return (ApiKeyCreatedView) view;
    }

    /** @return the view of an {@link Kind#ERROR} page. */
    public ErrorView error() {
        return (ErrorView) view;
    }
}
