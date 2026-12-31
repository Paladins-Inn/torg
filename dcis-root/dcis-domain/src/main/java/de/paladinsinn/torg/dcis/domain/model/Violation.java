/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.List;

/**
 * A violated DCIS rule: the field, a stable code (translated by the adapters) and the arguments of the message.
 *
 * <p>Codes: {@code violation.required}, {@code violation.length} (args min, max), {@code violation.pattern}
 * (args pattern), {@code violation.reserved} (args the reserved value), {@code violation.slug},
 * {@code violation.portrait-url}, {@code violation.unknown-faction}, {@code violation.unknown-cosm},
 * {@code violation.period}, {@code violation.url}, {@code violation.unknown-mission},
 * {@code violation.mission-without-faction}, {@code violation.faction-not-in-mission}, {@code violation.faction-mismatch},
 * {@code violation.registration-blocked}, {@code violation.retired}, {@code violation.not-a-participant},
 * {@code violation.unknown-note}, {@code violation.faction-not-in-note}, {@code violation.image-url},
 * {@code violation.image-foreign},
 * {@code violation.mission-ended}, {@code violation.note-not-active}, {@code violation.range} (args min, max),
 * {@code violation.briefing-full}, {@code violation.name-taken}, {@code violation.time-order} (args the earlier field),
 * {@code violation.not-in-future}, {@code violation.decision-point-not-due},
 * {@code violation.faction-not-in-decision-point} (args the faction), {@code violation.decision-point-rated},
 * {@code violation.unconfirmed}, {@code violation.language}.</p>
 *
 * @param field the name of the field violating the rule.
 * @param code  the stable violation code.
 * @param args  the arguments of the message.
 * @author klenkes74
 * @since 1.0.0
 */
public record Violation(String field, String code, List<Object> args) {
    /** The value is missing. */
    public static final String REQUIRED = "violation.required";
    /** The length is out of range (args min, max). */
    public static final String LENGTH = "violation.length";
    /** The value does not match a pattern (args pattern). */
    public static final String PATTERN = "violation.pattern";
    /** The text has characters that cannot be stored; no arguments. */
    public static final String CHARACTERS = "violation.characters";
    /** The value is a reserved word, such as the slug {@code new} (args the reserved value), or starts with one. */
    public static final String RESERVED = "violation.reserved";
    /** The value is no slug. */
    public static final String SLUG = "violation.slug";
    /** The value is no valid portrait url. */
    public static final String PORTRAIT_URL = "violation.portrait-url";
    /** The value is no valid url of a title image. */
    public static final String IMAGE_URL = "violation.image-url";
    /** The uploaded image belongs to somebody else than the caller or the owner of the data object. */
    public static final String IMAGE_FOREIGN = "violation.image-foreign";
    /** The faction is not known. */
    public static final String UNKNOWN_FACTION = "violation.unknown-faction";
    /** The cosm is not known. */
    public static final String UNKNOWN_COSM = "violation.unknown-cosm";
    /** The value is no positive ISO 8601 period, such as {@code P3M}. */
    public static final String PERIOD = "violation.period";
    /** The value is no {@code https://} URL. */
    public static final String URL = "violation.url";
    /** The mission does not exist or has been deleted. */
    public static final String UNKNOWN_MISSION = "violation.unknown-mission";
    /** The mission is assigned to no faction yet; an orga or admin has to assign one first. */
    public static final String MISSION_WITHOUT_FACTION = "violation.mission-without-faction";
    /** The faction is not one of the factions of the mission (args the factions of the mission). */
    public static final String FACTION_NOT_IN_MISSION = "violation.faction-not-in-mission";
    /**
     * The operative belongs to another faction than the briefing; only an explicit approval of the commander lets it
     * take part (args the faction of the operative, the faction of the briefing).
     */
    public static final String FACTION_MISMATCH = "violation.faction-mismatch";
    /** The commander declined the registration of the operative; only the commander registers it again. */
    public static final String REGISTRATION_BLOCKED = "violation.registration-blocked";
    /**
     * A participation restriction keeps the handler of the operative out of the gaming session: an inactive user
     * profile, a blacklist of a user profile, the arbitration-blocklist, or the handler block of the briefing
     * (ADR-056, ADR-060). One code for every cause, so the answer never tells who blocked whom.
     */
    public static final String PARTICIPATION_BLOCKED = "violation.participation-blocked";
    /**
     * The handler to block from a briefing is no user profile that the caller knows: neither visible to the caller,
     * nor the owner of a registered operative, nor blocked already (ADR-056; args the id).
     */
    public static final String UNKNOWN_HANDLER = "violation.unknown-handler";
    /** The commander of a briefing cannot be blocked from it as a handler (ADR-056). */
    public static final String HANDLER_IS_COMMANDER = "violation.handler-is-commander";
    /** The operative has been retired. */
    public static final String RETIRED = "violation.retired";
    /** The operative has no confirmed registration for the briefing. */
    public static final String NOT_A_PARTICIPANT = "violation.not-a-participant";
    /** The note to operatives does not exist, has been deleted, or the user may not see it. */
    public static final String UNKNOWN_NOTE = "violation.unknown-note";
    /** The faction is not one of the factions of the note to operatives (args the factions of the note). */
    public static final String FACTION_NOT_IN_NOTE = "violation.faction-not-in-note";
    /** The mission has ended at the date of the briefing. */
    public static final String MISSION_ENDED = "violation.mission-ended";
    /** The note to operatives is not active on the day of the report. */
    public static final String NOTE_NOT_ACTIVE = "violation.note-not-active";
    /** The number is out of range (args min, max). */
    public static final String RANGE = "violation.range";
    /** The briefing has no open place for another registration or confirmation. */
    public static final String BRIEFING_FULL = "violation.briefing-full";
    /**
     * The owner has another operative, retired ones included, with exactly this name. The comparison is the one of
     * the unique constraint of the database: case sensitive and without trimming.
     */
    public static final String NAME_TAKEN = "violation.name-taken";
    /** The user profile has not the role HANDLER, so it can not own an operative (ADR-041, ADR-056). */
    public static final String NOT_A_HANDLER = "violation.not-a-handler";
    /** The value is no known IANA time zone id, for example {@code Europe/Berlin} (ADR-044). */
    public static final String TIME_ZONE = "violation.time-zone";
    /** The time does not lie after the time of another field (args the name of the earlier field, ADR-062). */
    public static final String TIME_ORDER = "violation.time-order";
    /** The time does not lie in the future (ADR-062). */
    public static final String NOT_IN_FUTURE = "violation.not-in-future";
    /** The target time of the decision point has not been reached, so it can not be rated yet (ADR-062). */
    public static final String DECISION_POINT_NOT_DUE = "violation.decision-point-not-due";
    /** The faction is not one of the factions of the decision point (args the faction, ADR-062). */
    public static final String FACTION_NOT_IN_DECISION_POINT = "violation.faction-not-in-decision-point";
    /** A faction stands on both sides of the campaign (ADR-062). */
    public static final String FACTION_ON_BOTH_SIDES = "violation.faction-on-both-sides";
    /** The decision point has been rated, so its factions no longer change (ADR-062). */
    public static final String DECISION_POINT_RATED = "violation.decision-point-rated";
    /** The booking of a rating would make the XP balance of the faction negative (args the faction, decision F45). */
    public static final String XP_NEGATIVE = "violation.xp-negative";

    /** The user has to confirm a declaration or a statement and did not (ADR-041). */
    public static final String UNCONFIRMED = "violation.unconfirmed";
    /** The value is no language of the UI (ADR-044). */
    public static final String LANGUAGE = "violation.language";
    // Faction images (ADR-042, ADR-043).
    /** The image is no PNG, JPEG, or WebP image, or it is larger than the limit of the image function. */
    public static final String IMAGE_INVALID = "violation.image-invalid";
    /** The favicon of a faction is no square PNG image. */
    public static final String FAVICON = "violation.favicon";
    /** The URL of an image import is no https URL of a public server (args the URL). */
    public static final String IMAGE_IMPORT_FORBIDDEN = "violation.image-import-forbidden";
    /** The image could not be loaded from the URL of an image import (args the URL). */
    public static final String IMAGE_IMPORT_FAILED = "violation.image-import-failed";
    /** The uploaded image does not exist. */
    public static final String IMAGE_UNKNOWN = "violation.image-unknown";

    /**
     * Normalizes the arguments.
     *
     * @param field the name of the field violating the rule.
     * @param code  the stable violation code.
     * @param args  the arguments of the message.
     */
    public Violation {
        args = args == null ? List.of() : List.copyOf(args);
    }

    /**
     * @param field the field.
     * @param code  the code.
     * @param args  the message arguments.
     * @return the violation.
     */
    public static Violation of(final String field, final String code, final Object... args) {
        return new Violation(field, code, List.of(args));
    }

    /**
     * @return the English message of the violation.
     */
    public String message() {
        return switch (code) {
            case REQUIRED -> field + " must not be null.";
            case LENGTH -> field + ": The length of the string must be between " + args.get(0) + " and "
                    + args.get(1) + " characters long.";
            case PATTERN -> field + ": The string must match the pattern '" + args.get(0) + "'";
            case RESERVED -> field + ": The string must not be the reserved word '" + args.get(0) + "'.";
            case SLUG -> field + ": The string must be a slug of lowercase letters, digits and single hyphens.";
            case PORTRAIT_URL -> field + ": The portrait must be an uploaded image (/images/<uuid>) or an https URL.";
            case IMAGE_URL -> field + ": The image must be an uploaded image (/images/<uuid>) or an https URL.";
            case IMAGE_FOREIGN -> field + ": The uploaded image belongs to another user.";
            case UNKNOWN_FACTION -> field + ": The faction is not known.";
            case UNKNOWN_COSM -> field + ": The cosm is not known.";
            case PERIOD -> field + ": The value must be a positive ISO 8601 period, for example P3M.";
            case URL -> field + ": The value must be an https URL.";
            case UNKNOWN_MISSION -> field + ": The mission is not known.";
            case MISSION_WITHOUT_FACTION -> field + ": An orga or admin must assign a faction to the mission first.";
            case FACTION_NOT_IN_MISSION -> field + ": The faction is not assigned to the mission.";
            case FACTION_MISMATCH -> field + ": The operative belongs to the faction " + args.get(0)
                    + ", the briefing to the faction " + args.get(1) + "; the commander must approve explicitly.";
            case REGISTRATION_BLOCKED -> field + ": The registration was declined by the commander.";
            case RETIRED -> field + ": The operative has been retired.";
            case NOT_A_PARTICIPANT -> field + ": The operative takes no part.";
            case UNKNOWN_NOTE -> field + ": The note to operatives is not known.";
            case FACTION_NOT_IN_NOTE -> field + ": The faction is not assigned to the note to operatives.";
            case MISSION_ENDED -> field + ": The mission has ended at the date of the briefing.";
            case NOTE_NOT_ACTIVE -> field + ": The note to operatives is not active on the day of the report.";
            case RANGE -> field + ": The value must be between " + args.get(0) + " and " + args.get(1) + ".";
            case BRIEFING_FULL -> field + ": The briefing has no open place.";
            case NAME_TAKEN -> field + ": Another operative of the same owner has this name.";
            case TIME_ZONE -> field + ": The value must be a known IANA time zone id, for example Europe/Berlin.";
            case TIME_ORDER -> field + ": The time must lie after " + args.get(0) + ".";
            case NOT_IN_FUTURE -> field + ": The time must lie in the future.";
            case DECISION_POINT_NOT_DUE -> field + ": The target time of the decision point has not been reached.";
            case FACTION_NOT_IN_DECISION_POINT -> field + ": The faction " + args.get(0)
                    + " is not a faction of the decision point.";
            case DECISION_POINT_RATED -> field + ": The factions of a rated decision point do not change.";
            case UNCONFIRMED -> field + ": The statement must be confirmed.";
            case LANGUAGE -> field + ": The value must be a language of the DCIS.";
            case IMAGE_INVALID -> field + ": The image must be a PNG, JPEG, or WebP image within the size limit.";
            case FAVICON -> field + ": The favicon must be a square PNG image.";
            case IMAGE_IMPORT_FORBIDDEN -> field + ": The URL must be an https URL of a public server.";
            case IMAGE_IMPORT_FAILED -> field + ": The image could not be loaded from the URL.";
            case IMAGE_UNKNOWN -> field + ": The uploaded image does not exist.";
            case XP_NEGATIVE -> field + ": The rating would make the XP balance of the faction " + args.get(0)
                    + " negative.";
            default -> field + ": " + code;
        };
    }
}
