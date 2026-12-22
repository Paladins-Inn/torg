/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * A user profile in the list or as a tile (ADR-056).
 *
 * @param url             the detail page.
 * @param name            the name of the profile.
 * @param roles           the translated roles.
 * @param publiclyVisible whether the profile is public.
 * @param deleted         whether the profile has been deactivated.
 * @param canManage       whether the viewer may edit the profile and change its state.
 * @param editUrl         the edit page.
 */
public record UserProfileRow(String url, String name, List<String> roles, boolean publiclyVisible, boolean deleted,
                             boolean canManage, String editUrl) {
}
