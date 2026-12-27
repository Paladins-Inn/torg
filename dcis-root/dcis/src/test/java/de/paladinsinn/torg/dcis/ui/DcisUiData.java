/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The synthetic data of the DCIS UI tests (ADR-058, concept {@code testing.adoc}: own rows for a special case).
 *
 * <p>The profiles of {@code dcis-data-test} carry an invented issuer, while the OIDC stand-in issues tokens with the
 * issuer {@code http://localhost:<port>/ui-test}. The UI tests therefore insert rows of their own with the issuer of
 * the running stand-in, and remove them again, because the PostgreSQL container is shared by all test classes of the
 * module. All rows live in the faction {@value #FACTION_SLUG}; every id starts with {@value #ID_PREFIX}, and every name
 * starts with {@code SYN-UI-}.</p>
 *
 * <p>Content: one faction; one user profile per persona of {@link DcisPersonas} with the roles of its groups; two
 * operatives of handler A and one of handler B, whose profile is not publicly visible; one mission with a briefing of
 * the commander, its debrief, and a report of the commander, each with one operative of handler A; history entries of
 * the types {@code PUBLIC}, {@code PRIVATE}, and {@code SECRET} on that operative and on the report; twelve further
 * operatives of handler A with names of {@value #LONG_NAME_LENGTH} characters for the list pages; and
 * {@value #LASTING_NOTES} notes to operatives that are active for a century plus one that is active on
 * {@value #DATED_NOTE_DAY} only, so that the note select box of the report form has more than 20 entries and becomes
 * searchable (ADR-034).</p>
 */
public final class DcisUiData {
    /** The faction (tenant) of the UI data. */
    public static final String FACTION_SLUG = "syn-ui-faction";
    /** The prefix of the ids of all rows of the UI data. */
    public static final String ID_PREFIX = "9a000000-";

    /** The faction. */
    public static final UUID FACTION = id(0x0000, 1);
    /** The user profile of {@link DcisPersonas#HANDLER_A}. */
    public static final UUID PROFILE_HANDLER_A = id(0x8001, 1);
    /** The user profile of {@link DcisPersonas#HANDLER_B}. */
    public static final UUID PROFILE_HANDLER_B = id(0x8001, 2);
    /** The user profile of {@link DcisPersonas#COMMANDER}. */
    public static final UUID PROFILE_COMMANDER = id(0x8001, 3);
    /** The user profile of {@link DcisPersonas#ORGA}. */
    public static final UUID PROFILE_ORGA = id(0x8001, 4);
    /** The user profile of {@link DcisPersonas#JUDGE}. */
    public static final UUID PROFILE_JUDGE = id(0x8001, 5);
    /** The user profile of {@link DcisPersonas#ADMIN}. */
    public static final UUID PROFILE_ADMIN = id(0x8001, 6);

    /** The start of the names of the operatives of handler A that the list shows first. */
    public static final String HANDLER_A_OPERATIVE_PREFIX = "SYN-UI-A";
    /** The operative of handler A with briefing, debrief, report, and history entries. */
    public static final UUID OPERATIVE_A1 = id(0x8002, 1);
    /** The name of {@link #OPERATIVE_A1}. */
    public static final String OPERATIVE_A1_NAME = "SYN-UI-A1 Alder Quill";
    /** The second operative of handler A. */
    public static final UUID OPERATIVE_A2 = id(0x8002, 2);
    /** The name of {@link #OPERATIVE_A2}. */
    public static final String OPERATIVE_A2_NAME = "SYN-UI-A2 Birch Vane";
    /** The operative of handler B. */
    public static final UUID OPERATIVE_B1 = id(0x8002, 3);
    /** The name of {@link #OPERATIVE_B1}. */
    public static final String OPERATIVE_B1_NAME = "SYN-UI-B1 Cedar Holt";
    /** The number of the operatives of handler A with long names. */
    public static final int LONG_NAME_OPERATIVES = 12;
    /** The length of the long names. */
    public static final int LONG_NAME_LENGTH = 60;

    /** The mission. */
    public static final UUID MISSION = id(0x8003, 1);
    /** The briefing of the commander. */
    public static final UUID BRIEFING = id(0x8004, 1);
    /** The debrief of the briefing. */
    public static final UUID DEBRIEF = id(0x8005, 1);
    /** The number of the notes to operatives that are active for a century, from 2026-01-01 on. */
    public static final int LASTING_NOTES = 21;
    /** The note to operatives that is active on {@value #DATED_NOTE_DAY} only. */
    public static final UUID DATED_NOTE = id(0x8008, 100);
    /** The name of {@link #DATED_NOTE}. */
    public static final String DATED_NOTE_NAME = "SYN-UI-Dated Rumour";
    /** The only day on which {@link #DATED_NOTE} is active. */
    public static final String DATED_NOTE_DAY = "2026-03-01";

    /** The report of the commander. */
    public static final UUID REPORT = id(0x8006, 1);
    /** The name of {@link #REPORT}. */
    public static final String REPORT_NAME = "SYN-UI-Report";

    private static final String CREATED = "2026-01-01T00:00:00Z";
    private static final String CORE_EARTH = "core-earth";
    /** The Codex id of the cosm Core Earth, as in the open data. */
    private static final String CORE_EARTH_ID = "f56ffdc1-8637-4ebb-835f-4a39e24f21da";
    private static final String LONG_NAME_FILLER =
            "Pathfinder of the Long Roads and the Far Frontier";
    private static final String ID_PATTERN = ID_PREFIX + "%";
    private static final List<String> HISTORY_TYPES = List.of("PUBLIC", "PRIVATE", "SECRET");
    private static final LocalDate FIRST_HISTORY_DAY = LocalDate.of(2026, 1, 2);
    /**
     * The ids of the rows of a table with a faction table whose id starts with {@value #ID_PREFIX} or whose only
     * faction is {@value #FACTION_SLUG}; parameters: the id pattern, the faction slug twice.
     */
    private static final String ONLY_IN_THE_FACTION = "SELECT o.id FROM %1$s o WHERE o.id::text LIKE ?"
            + " OR (EXISTS (SELECT 1 FROM %2$s f WHERE f.%3$s = o.id AND f.faction_slug = ?)"
            + " AND NOT EXISTS (SELECT 1 FROM %2$s f WHERE f.%3$s = o.id AND f.faction_slug <> ?))";

    private DcisUiData() {
    }

    /**
     * Inserts the UI data.
     *
     * @param jdbc   the database of the DCIS.
     * @param issuer the issuer of the OIDC stand-in; the user profiles carry it, so a login finds them.
     */
    public static void insert(final JdbcTemplate jdbc, final String issuer) {
        insertFaction(jdbc);
        insertProfiles(jdbc, issuer);
        insertOperatives(jdbc);
        insertCampaign(jdbc);
        insertHistory(jdbc);
        insertNotes(jdbc);
    }

    /**
     * Deletes the UI data, child before parent, also the rows that the DCIS wrote during the UI tests:
     * <ol>
     *     <li>history entries whose id, owner, or creator starts with {@value #ID_PREFIX}, the history entries of the
     *     deleted missions and notes to operatives, and the ones created by a profile of a persona;</li>
     *     <li>reports (with their participants) whose id or commander starts with {@value #ID_PREFIX}, of the faction
     *     {@value #FACTION_SLUG}, or answering a deleted note, and the participations of the operatives of the UI
     *     data in other reports;</li>
     *     <li>notes to operatives whose id starts with {@value #ID_PREFIX} or whose only faction is
     *     {@value #FACTION_SLUG}, and the faction {@value #FACTION_SLUG} of the other notes;</li>
     *     <li>debriefs (with their operative debriefs) whose id starts with {@value #ID_PREFIX} or of a deleted
     *     briefing, and the operative debriefs of the operatives of the UI data;</li>
     *     <li>briefings (with their participants) whose id or commander starts with {@value #ID_PREFIX}, of the
     *     faction {@value #FACTION_SLUG}, or of a deleted mission, and the participations of the operatives of the UI
     *     data in other briefings;</li>
     *     <li>missions whose id starts with {@value #ID_PREFIX} or whose only faction is {@value #FACTION_SLUG}, and
     *     the faction {@value #FACTION_SLUG} of the other missions;</li>
     *     <li>operatives whose id or owner starts with {@value #ID_PREFIX} or of the faction
     *     {@value #FACTION_SLUG};</li>
     *     <li>user profiles whose id starts with {@value #ID_PREFIX} or whose subject starts with
     *     {@value DcisPersonas#SUBJECT_PREFIX} (a login may have created one of the personas under another id), with
     *     their roles, commander factions, and blacklists, the commander faction {@value #FACTION_SLUG} of other
     *     profiles, and blacklist entries of other profiles that block a profile of the UI data;</li>
     *     <li>the faction {@value #FACTION_SLUG}.</li>
     * </ol>
     *
     * @param jdbc the database of the DCIS.
     */
    public static void remove(final JdbcTemplate jdbc) {
        String missions = ids(jdbc, ONLY_IN_THE_FACTION.formatted("dcis_mission", "dcis_mission_faction", "mission_id"),
                ID_PATTERN, FACTION_SLUG, FACTION_SLUG);
        String notes = ids(jdbc, ONLY_IN_THE_FACTION.formatted("dcis_note_to_operatives",
                "dcis_note_to_operatives_faction", "note_id"), ID_PATTERN, FACTION_SLUG, FACTION_SLUG);
        String reports = ids(jdbc, "SELECT id FROM dcis_report WHERE id::text LIKE ? OR faction_slug = ?"
                + " OR commander_profile_id::text LIKE ? OR note_id = ANY(?::uuid[])",
                ID_PATTERN, FACTION_SLUG, ID_PATTERN, notes);
        String briefings = ids(jdbc, "SELECT id FROM dcis_briefing WHERE id::text LIKE ? OR faction_slug = ?"
                + " OR commander_profile_id::text LIKE ? OR mission_id = ANY(?::uuid[])",
                ID_PATTERN, FACTION_SLUG, ID_PATTERN, missions);
        String debriefs = ids(jdbc, "SELECT id FROM dcis_debrief WHERE id::text LIKE ? OR briefing_id = ANY(?::uuid[])",
                ID_PATTERN, briefings);
        String profiles = ids(jdbc, "SELECT id FROM torg_user_profile WHERE id::text LIKE ? OR subject LIKE ?",
                ID_PATTERN, DcisPersonas.SUBJECT_PREFIX + "%");

        jdbc.update("DELETE FROM history_entry WHERE id::text LIKE ? OR owner_id::text LIKE ?"
                        + " OR creator_profile_id::text LIKE ? OR owner_id = ANY(?::uuid[])"
                        + " OR owner_id = ANY(?::uuid[]) OR creator_profile_id = ANY(?::uuid[])",
                ID_PATTERN, ID_PATTERN, ID_PATTERN, missions, notes, profiles);
        jdbc.update("DELETE FROM dcis_report_participant WHERE report_id = ANY(?::uuid[]) OR operative_id::text LIKE ?",
                reports, ID_PATTERN);
        jdbc.update("DELETE FROM dcis_report WHERE id = ANY(?::uuid[])", reports);
        // The faction rows of a deleted note go with it (ON DELETE CASCADE).
        jdbc.update("DELETE FROM dcis_note_to_operatives WHERE id = ANY(?::uuid[])", notes);
        jdbc.update("DELETE FROM dcis_note_to_operatives_faction WHERE faction_slug = ?", FACTION_SLUG);
        jdbc.update("DELETE FROM dcis_operative_debrief WHERE debrief_id = ANY(?::uuid[]) OR operative_id::text LIKE ?",
                debriefs, ID_PATTERN);
        jdbc.update("DELETE FROM dcis_debrief WHERE id = ANY(?::uuid[])", debriefs);
        jdbc.update("DELETE FROM dcis_briefing_participant WHERE briefing_id = ANY(?::uuid[])"
                + " OR operative_id::text LIKE ?", briefings, ID_PATTERN);
        jdbc.update("DELETE FROM dcis_briefing WHERE id = ANY(?::uuid[])", briefings);
        jdbc.update("DELETE FROM dcis_mission_faction WHERE mission_id = ANY(?::uuid[]) OR faction_slug = ?",
                missions, FACTION_SLUG);
        jdbc.update("DELETE FROM dcis_mission WHERE id = ANY(?::uuid[])", missions);
        jdbc.update("DELETE FROM dcis_operative WHERE id::text LIKE ? OR faction_slug = ?"
                + " OR owner_profile_id::text LIKE ?", ID_PATTERN, FACTION_SLUG, ID_PATTERN);
        jdbc.update("DELETE FROM dcis_user_profile_commander_faction WHERE user_profile_id = ANY(?::uuid[])"
                + " OR faction_slug = ?", profiles, FACTION_SLUG);
        jdbc.update("DELETE FROM dcis_user_profile_blacklist WHERE user_profile_id = ANY(?::uuid[])"
                + " OR blocked_id = ANY(?::uuid[])", profiles, profiles);
        // The roles, the history, and the API keys of the shared profiles go with them (ON DELETE CASCADE, ADR-064).
        jdbc.update("DELETE FROM torg_user_profile WHERE id = ANY(?::uuid[])", profiles);
        jdbc.update("DELETE FROM dcis_faction WHERE id::text LIKE ? OR slug = ?", ID_PATTERN, FACTION_SLUG);
    }

    /**
     * @param index the number of the operative with a long name, from {@code 1} to {@value #LONG_NAME_OPERATIVES}.
     * @return the name of {@value #LONG_NAME_LENGTH} characters, for example {@code SYN-UI-L01 Pathfinder of ...}.
     */
    public static String longName(final int index) {
        return ("SYN-UI-L%02d ".formatted(index) + LONG_NAME_FILLER).substring(0, LONG_NAME_LENGTH);
    }

    /**
     * @param index the number of the operative with a long name, from {@code 1} to {@value #LONG_NAME_OPERATIVES}.
     * @return the id of the operative.
     */
    public static UUID longNameOperative(final int index) {
        return id(0x8002, 100 + index);
    }

    /**
     * Inserts further operatives of handler A, for a test class that needs a long list of operatives, for example the
     * picker of a briefing. {@link #remove} deletes them with the other operatives of the faction.
     *
     * @param jdbc  the database of the DCIS.
     * @param count the number of the further operatives.
     */
    public static void insertFurtherOperatives(final JdbcTemplate jdbc, final int count) {
        IntStream.rangeClosed(1, count).forEach(index -> insertOperative(jdbc, furtherOperative(index),
                PROFILE_HANDLER_A, furtherOperativeName(index), "pilot", 0));
    }

    /**
     * @param index the number of the further operative, from {@code 1} on.
     * @return the name of the further operative, for example {@code SYN-UI-F01 Rowan Pike}.
     */
    public static String furtherOperativeName(final int index) {
        return "SYN-UI-F%02d Rowan Pike".formatted(index);
    }

    /**
     * @param index the number of the further operative, from {@code 1} on.
     * @return the id of the further operative.
     */
    public static UUID furtherOperative(final int index) {
        return id(0x8002, 200 + index);
    }

    /**
     * @param index the number of the note that is active for a century, from {@code 1} to {@value #LASTING_NOTES}.
     * @return the name of the note, for example {@code SYN-UI-N01 Rumour}.
     */
    public static String noteName(final int index) {
        return "SYN-UI-N%02d Rumour".formatted(index);
    }

    /**
     * @param index the number of the note that is active for a century, from {@code 1} to {@value #LASTING_NOTES}.
     * @return the id of the note.
     */
    public static UUID note(final int index) {
        return id(0x8008, index);
    }

    /**
     * @param persona a persona that signs in.
     * @return the id of the user profile of the persona.
     * @throws IllegalArgumentException if the persona does not sign in, for example {@link DcisPersonas#ANONYMOUS}.
     */
    public static UUID profileOf(final Persona persona) {
        int index = DcisPersonas.SIGNED_IN.indexOf(persona);
        if (index < 0) {
            throw new IllegalArgumentException("The persona " + persona + " does not sign in and has no user profile.");
        }
        return id(0x8001, index + 1);
    }

    /**
     * @param jdbc      the database of the DCIS.
     * @param query     a query of ids.
     * @param arguments the parameters of the query.
     * @return the ids that the query finds, as a PostgreSQL array literal for {@code = ANY(?::uuid[])}.
     */
    private static String ids(final JdbcTemplate jdbc, final String query, final Object... arguments) {
        return jdbc.queryForList(query, UUID.class, arguments).stream()
                .map(UUID::toString)
                .collect(Collectors.joining(",", "{", "}"));
    }

    private static void insertFaction(final JdbcTemplate jdbc) {
        jdbc.update("INSERT INTO dcis_faction (id, version, created, modified, slug, name, description, cosm, cosm_id)"
                        + " VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?, ?, ?)",
                FACTION, CREATED, CREATED, FACTION_SLUG, "SYN-UI-Faction", "Invented faction of the UI tests.",
                CORE_EARTH, UUID.fromString(CORE_EARTH_ID));
    }

    private static void insertProfiles(final JdbcTemplate jdbc, final String issuer) {
        for (Persona persona : DcisPersonas.SIGNED_IN) {
            UUID profile = profileOf(persona);
            jdbc.update("INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject, user_name, name,"
                            + " publicly_visible) VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?, ?, ?)",
                    profile, CREATED, CREATED, issuer, persona.subject(), persona.userName(), persona.displayName(),
                    !DcisPersonas.HANDLER_B.equals(persona));
            for (UserRole role : DcisPersonas.roles(persona)) {
                jdbc.update("INSERT INTO torg_user_profile_role (user_profile_id, role) VALUES (?, ?)",
                        profile, role.getGroup());
            }
        }
        jdbc.update("INSERT INTO dcis_user_profile_commander_faction (user_profile_id, faction_slug) VALUES (?, ?)",
                PROFILE_COMMANDER, FACTION_SLUG);
    }

    private static void insertOperatives(final JdbcTemplate jdbc) {
        insertOperative(jdbc, OPERATIVE_A1, PROFILE_HANDLER_A, OPERATIVE_A1_NAME, "fighter", 120);
        insertOperative(jdbc, OPERATIVE_A2, PROFILE_HANDLER_A, OPERATIVE_A2_NAME, "mechanic", 40);
        insertOperative(jdbc, OPERATIVE_B1, PROFILE_HANDLER_B, OPERATIVE_B1_NAME, "scout", 0);
        IntStream.rangeClosed(1, LONG_NAME_OPERATIVES).forEach(index -> insertOperative(jdbc,
                longNameOperative(index), PROFILE_HANDLER_A, longName(index), "medic", index));
    }

    private static void insertOperative(final JdbcTemplate jdbc, final UUID id, final UUID owner, final String name,
                                        final String occupation, final long xp) {
        jdbc.update("INSERT INTO dcis_operative (id, version, created, owner_profile_id, owner_since, name,"
                        + " faction_slug, cosm_slug, occupation, xp, money, description)"
                        + " VALUES (?, 0, ?::timestamptz, ?, ?::timestamptz, ?, ?, ?, ?, ?, ?, ?)",
                id, CREATED, owner, CREATED, name, FACTION_SLUG, CORE_EARTH, occupation, xp, 0L,
                "Invented operative of the UI tests.");
    }

    private static void insertCampaign(final JdbcTemplate jdbc) {
        // The mission stays available for a century, so the forms offer it on every day the tests run.
        jdbc.update("INSERT INTO dcis_mission (id, version, created, modified, name, description, start_date, period,"
                        + " published, success_criteria, good_success_criteria, outstanding_success_criteria)"
                        + " VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?::timestamptz, ?, true, ?, ?, ?)",
                MISSION, CREATED, CREATED, "SYN-UI-Mission", "Invented mission of the UI tests.", CREATED, "P100Y",
                "Invented success.", "Invented good success.", "Invented outstanding success.");
        jdbc.update("INSERT INTO dcis_mission_faction (mission_id, faction_slug) VALUES (?, ?)", MISSION,
                FACTION_SLUG);
        jdbc.update("INSERT INTO dcis_briefing (id, version, created, modified, mission_id, faction_slug,"
                        + " commander_profile_id, session_date, location)"
                        + " VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?, ?::timestamptz, ?)",
                BRIEFING, CREATED, CREATED, MISSION, FACTION_SLUG, PROFILE_COMMANDER, "2026-02-01T18:00:00Z",
                "SYN-UI-Table");
        jdbc.update("INSERT INTO dcis_briefing_participant (briefing_id, operative_id, status) VALUES (?, ?, ?)",
                BRIEFING, OPERATIVE_A1, "CONFIRMED");
        jdbc.update("INSERT INTO dcis_debrief (id, version, created, modified, briefing_id, success, description)"
                        + " VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?)",
                DEBRIEF, CREATED, CREATED, BRIEFING, "GOOD", "Invented outcome of the UI tests.");
        jdbc.update("INSERT INTO dcis_operative_debrief (debrief_id, operative_id, description, success)"
                + " VALUES (?, ?, ?, ?)", DEBRIEF, OPERATIVE_A1, "Invented performance.", "OUTSTANDING");
        jdbc.update("INSERT INTO dcis_report (id, version, created, modified, name, commander_profile_id, faction_slug,"
                        + " report_date, success) VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?,"
                        + " ?::timestamptz, ?)",
                REPORT, CREATED, CREATED, REPORT_NAME, PROFILE_COMMANDER, FACTION_SLUG, "2026-01-15T20:00:00Z",
                "SUCCESS");
        jdbc.update("INSERT INTO dcis_report_participant (report_id, operative_id, status, description, success)"
                + " VALUES (?, ?, ?, ?, ?)", REPORT, OPERATIVE_A1, "CONFIRMED", "Invented performance.", "SUCCESS");
    }

    private static void insertNotes(final JdbcTemplate jdbc) {
        IntStream.rangeClosed(1, LASTING_NOTES).forEach(index -> insertNote(jdbc, note(index), noteName(index),
                CREATED, "P100Y"));
        insertNote(jdbc, DATED_NOTE, DATED_NOTE_NAME, DATED_NOTE_DAY + "T00:00:00Z", "P1D");
    }

    private static void insertNote(final JdbcTemplate jdbc, final UUID id, final String name, final String start,
                                   final String period) {
        // Published before every run of the tests, so a commander may choose the note in the report form.
        jdbc.update("INSERT INTO dcis_note_to_operatives (id, version, created, name, description, publish_date,"
                        + " start_date, period) VALUES (?, 0, ?::timestamptz, ?, ?, ?::timestamptz, ?::timestamptz, ?)",
                id, CREATED, name, "Invented note of the UI tests.", CREATED, start, period);
        jdbc.update("INSERT INTO dcis_note_to_operatives_faction (note_id, faction_slug) VALUES (?, ?)", id,
                FACTION_SLUG);
    }

    private static void insertHistory(final JdbcTemplate jdbc) {
        for (int i = 0; i < HISTORY_TYPES.size(); i++) {
            String type = HISTORY_TYPES.get(i);
            OffsetDateTime created = FIRST_HISTORY_DAY.plusDays(i).atTime(LocalTime.NOON).atOffset(ZoneOffset.UTC);
            insertHistoryEntry(jdbc, id(0x8007, i + 1), "OPERATIVE", OPERATIVE_A1, PROFILE_HANDLER_A, type,
                    "SYN-UI " + type.toLowerCase(Locale.ROOT) + " entry of the operative", created);
            insertHistoryEntry(jdbc, id(0x8007, i + 11), "REPORT", REPORT, PROFILE_COMMANDER, type,
                    "SYN-UI " + type.toLowerCase(Locale.ROOT) + " entry of the report", created);
        }
    }

    private static void insertHistoryEntry(final JdbcTemplate jdbc, final UUID id, final String ownerType,
                                           final UUID owner, final UUID creator, final String type,
                                           final String data, final OffsetDateTime created) {
        jdbc.update("INSERT INTO history_entry (id, owner_type, owner_id, creator_profile_id, type, data, created,"
                        + " modified) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                id, ownerType, owner, creator, type, data, created, created);
    }

    private static UUID id(final int group, final int number) {
        return UUID.fromString(ID_PREFIX + "0000-4000-%04x-%012d".formatted(group, number));
    }
}
