/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Synthetic decision points for the tests of the REST API, the web UI, and the UI tests (ADR-062), written straight
 * into the shared test database, and their removal. The time window of {@link #SEED_FROM} to {@link #SEED_TO} with the
 * faction {@code delphi-council} covers the synthetic mission, its debrief, the report, and the note to operatives of
 * the test data. The tests change XP balances; {@link #cleanUp()} restores the balances it found and removes the
 * decision points, their factions, and every history entry that the tests wrote for them or for the balances.
 */
public final class DecisionPointTestData {
    /** The faction of the synthetic test data. */
    public static final String HOME = "delphi-council";
    /** The second faction of the synthetic test data. */
    public static final String OTHER = "other-faction";
    /** The start of the window that covers the synthetic campaign data. */
    public static final Instant SEED_FROM = Instant.parse("2026-01-01T00:00:00Z");
    /** The end of the window that covers the synthetic campaign data. */
    public static final Instant SEED_TO = Instant.parse("2026-04-30T23:59:59Z");
    /** The name of the published synthetic mission of the test data. */
    public static final String SEED_MISSION = "SYN Mission";

    private final JdbcTemplate jdbc;
    private final Instant started = Instant.now();
    private final List<UUID> points = new ArrayList<>();
    private final Map<UUID, Integer> balances = new LinkedHashMap<>();

    /**
     * @param jdbc the access to the shared test database; the balances found now are restored by {@link #cleanUp()}.
     */
    public DecisionPointTestData(final JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        jdbc.query("select faction_id, balance from dcis_faction_xp",
                row -> {
                    balances.put(row.getObject(1, UUID.class), row.getInt(2));
                });
    }

    /**
     * Remembers a decision point that the test created another way, for the cleanup.
     *
     * @param id the id of the decision point.
     */
    public void remember(final UUID id) {
        points.add(id);
    }

    /**
     * @param name     the name.
     * @param from     the earliest start.
     * @param to       the target time.
     * @param rated    {@code true} for a rated decision point with an award per faction.
     * @param factions the faction slugs.
     * @return the id of the new decision point.
     */
    public UUID insert(final String name, final Instant from, final Instant to, final boolean rated,
                       final String... factions) {
        UUID id = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("insert into dcis_decision_point (id, version, created, modified, name, short_description,"
                        + " long_text, earliest_start, target, rated) values (?, 0, ?, ?, ?, ?, ?, ?, ?, ?)",
                id, now, now, name, "Synthetic short description of " + name,
                "## Synthetic world history\n\nThe invented world of **" + name + "** changes.",
                Timestamp.from(from), Timestamp.from(to), rated ? now : null);
        int xp = 2;
        for (String faction : factions) {
            jdbc.update("insert into dcis_decision_point_faction (decision_point_id, faction_slug, xp, balance_after)"
                    + " values (?, ?, ?, ?)", id, faction, rated ? xp : null, rated ? xp + 10 : null);
            xp += 3;
        }
        points.add(id);
        return id;
    }

    /**
     * @param id the decision point.
     */
    public void delete(final UUID id) {
        jdbc.update("update dcis_decision_point set deleted = ? where id = ?", Timestamp.from(Instant.now()), id);
    }

    /**
     * Moves the time window of a decision point, for example into the past so that it is due.
     *
     * @param id   the decision point.
     * @param from the earliest start.
     * @param to   the target time.
     */
    public void move(final UUID id, final Instant from, final Instant to) {
        jdbc.update("update dcis_decision_point set earliest_start = ?, target = ? where id = ?",
                Timestamp.from(from), Timestamp.from(to), id);
    }

    /**
     * Removes the decision points of the test and their history, the history of the XP balances written since the
     * start of the test, and restores the balances found at the start.
     */
    public void cleanUp() {
        for (UUID id : points) {
            jdbc.update("delete from history_entry where owner_id = ?", id);
            jdbc.update("delete from dcis_decision_point_faction where decision_point_id = ?", id);
            jdbc.update("delete from dcis_decision_point where id = ?", id);
        }
        jdbc.update("delete from history_entry where owner_type = 'FACTION' and created >= ?"
                + " and (data like 'Booked % XP for world history %' or data like 'Booked % XP for decision point %'"
                + " or data like 'Changed XP from %'"
                + " or data like 'SYN XP%')", Timestamp.from(started));
        jdbc.update("delete from dcis_faction_xp where created >= ?", Timestamp.from(started));
        balances.forEach((faction, balance) ->
                jdbc.update("update dcis_faction_xp set balance = ? where faction_id = ?", balance, faction));
    }
}
