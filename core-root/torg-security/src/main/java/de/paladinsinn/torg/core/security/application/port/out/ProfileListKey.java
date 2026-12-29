/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.out;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * An additional filter and sort key of the profile list, given by the application (ADR-064): a set of values that the
 * application stores for its profiles in an entity of its own, for example the factions of the commanders of the DCIS.
 * The database filters and sorts by it, and only the profiles that the viewer lists anyway count.
 *
 * <p>Each value of a profile is one row of {@link #entity()}. The list sorts by the first value of a profile in the
 * order of {@link #choices}, then by the name; the profiles without a value come last.</p>
 *
 * @author klenkes74
 * @since 4.4.0
 */
public interface ProfileListKey {
    /**
     * @return the request parameter of the filter, also the value of the parameter {@code sort} for this key; the same in
     *         the web UI and in the REST API.
     */
    String parameter();

    /**
     * @return the message key of the label of the filter, the column, and the sort key.
     */
    String labelKey();

    /**
     * @return the message key of the option that shows the profiles with every value.
     */
    String allKey();

    /**
     * @return the role that a profile needs so that its values count.
     */
    String role();

    /**
     * @return the JPA entity with one row for each value of a profile.
     */
    Class<?> entity();

    /**
     * @return the field of the entity with the id of the profile.
     */
    String profileField();

    /**
     * @return the field of the entity with the value, a text.
     */
    String valueField();

    /**
     * @param everyProfile whether the viewer lists every active profile; otherwise only the public profiles count for
     *                     the question which values are in use.
     * @param selected     the chosen value, always offered if the application knows it; may be {@code null}.
     * @return the offered values in the alphabetical order of their labels in the language of the request.
     */
    List<Choice> choices(boolean everyProfile, String selected);

    /**
     * @param profiles the ids of profiles that the viewer sees.
     * @return the labels of the values of each profile in alphabetical order; a profile without values is missing.
     */
    Map<UUID, List<String>> labels(Collection<UUID> profiles);

    /**
     * A value of the key.
     *
     * @param value the stored value.
     * @param label its name for the reader.
     */
    record Choice(String value, String label) {
    }
}
