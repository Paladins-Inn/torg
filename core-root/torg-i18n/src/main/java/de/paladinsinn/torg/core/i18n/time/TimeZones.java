/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * IANA time zone ids (ADR-044): checks ids from users, browsers, and profiles, and lists the zones of a searchable
 * select.
 */
public final class TimeZones {
    /** The id of UTC, the default zone and the zone of every REST API. */
    public static final String UTC = "UTC";

    /** The regions of the IANA database that the select offers; legacy aliases such as {@code US/Eastern} are left out. */
    private static final Pattern REGION = Pattern.compile(
            "(Africa|America|Antarctica|Arctic|Asia|Atlantic|Australia|Europe|Indian|Pacific)/.+");

    private TimeZones() {
    }

    /**
     * @param id a zone id, may be {@code null}.
     * @return the zone if the id is a region id known to the JDK (including aliases such as {@code Etc/UTC}); empty for
     *         {@code null}, blank, unknown, or offset ids such as {@code +02:00}.
     */
    public static Optional<ZoneId> parse(String id) {
        if (id == null) {
            return Optional.empty();
        }
        var trimmed = id.strip();
        if (!ZoneId.getAvailableZoneIds().contains(trimmed)) {
            return Optional.empty();
        }
        return Optional.of(ZoneId.of(trimmed));
    }

    /**
     * @param at       the instant the offsets of the labels belong to, usually now.
     * @param locale   the language of the zone names in the labels.
     * @param selected the zone the select shows as chosen; it is added if the list lacks it. May be {@code null}.
     * @return {@code UTC} and the zones of the IANA regions, sorted by id, each with a label such as
     *         {@code Europe/Berlin – Central European Time (UTC+01:00)}.
     */
    public static List<TimeZoneOption> options(Instant at, Locale locale, ZoneId selected) {
        Set<String> ids = new TreeSet<>(Comparator.naturalOrder());
        ids.add(UTC);
        for (var id : ZoneId.getAvailableZoneIds()) {
            if (REGION.matcher(id).matches()) {
                ids.add(id);
            }
        }
        if (selected != null) {
            ids.add(selected.getId());
        }
        var options = new ArrayList<TimeZoneOption>(ids.size());
        for (var id : ids) {
            options.add(new TimeZoneOption(id, label(ZoneId.of(id), at, locale)));
        }
        return List.copyOf(options);
    }

    /**
     * @param zone   the zone.
     * @param at     the instant of the offset.
     * @param locale the language of the zone name.
     * @return the label of the zone, for example {@code America/New York – Eastern Time (UTC-05:00)}.
     */
    public static String label(ZoneId zone, Instant at, Locale locale) {
        var offset = zone.getRules().getOffset(at);
        var offsetText = offset.getTotalSeconds() == 0 ? "+00:00" : offset.getId();
        return zone.getId().replace('_', ' ') + " – " + zone.getDisplayName(TextStyle.FULL, locale)
                + " (UTC" + offsetText + ")";
    }
}
