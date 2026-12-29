/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.persistence.history.FieldChange;
import de.paladinsinn.torg.core.persistence.history.web.ChangesView;
import de.paladinsinn.torg.core.persistence.history.web.HistoryTexts;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryChangeQuery;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeExtension;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;
import java.util.UUID;

/**
 * The changed values of a history entry of a user profile (ADR-053, ADR-066) as a fragment, which the history tab loads when
 * the reader opens an entry.
 */
@Controller
@RequestMapping("${torg.security.web.base-path:" + UserProfileWebSettings.DEFAULT_BASE_PATH + "}")
@RequiredArgsConstructor
public class UserProfileHistoryChangesController {
    private final ProfileHistoryChangeQuery query;
    private final UserProfileQuery profiles;
    private final ProfileAccess access;
    private final SecurityCallerFactory callers;
    private final UserTime time;
    private final RoleScopeNames scopes;
    private final List<ProfileChangeExtension> extensions;

    /**
     * @param id             the id of the profile.
     * @param entry          the id of the history entry.
     * @param authentication the reader.
     * @param model          the model.
     * @return the fragment.
     */
    @GetMapping(UserProfilePagesController.BY_ID + "/" + UserProfileViews.TAB_HISTORY + "/{entry}/"
            + UserProfileViews.CHANGES)
    public String changes(@PathVariable final UUID id, @PathVariable final UUID entry,
                          final Authentication authentication, final Model model) {
        SecurityCaller caller = callers.from(authentication);
        ProfileChanges changes = query.changes(id, entry, caller);
        UserProfileTexts t = UserProfileTexts.forLocale(LocaleContextHolder.getLocale());
        model.addAttribute("view", ChangesView.of(HistoryTexts.forLocale(t.locale()), changes.previousKnown(),
                changes.changes().stream().map(change -> new FieldChange(change.field(),
                                change.beforeHidden() ? ChangesView.NOT_SHOWN : change.before(), change.after()))
                        .toList(),
                new ProfileChangeLabels(t, scopes, extensions, access.viewer(caller, profiles.get(id, caller))),
                time::dateTime));
        return ChangesView.VIEW;
    }
}
