/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * One evidence of a consent in the list of the admins (ADR-041).
 *
 * @param id           the id of the evidence.
 * @param operativeUrl the detail page of the operative.
 * @param operative    the id of the operative.
 * @param profileUrl   the search of the user profile; {@code null} after its deletion.
 * @param profile      the id of the user profile.
 * @param name         the name of the handler at the time of the consent.
 * @param email        the email address at the time of the consent; {@code null} if the profile had none.
 * @param granted      the time of the consent.
 * @param ended        the time of its end; {@code null} while it exists.
 * @param declaration  the version of the declaration.
 * @param language     the ISO 639-1 code of the language of the declaration.
 * @param languageName the name of the language.
 * @param paragraphs   the text of the declaration; empty if it is unknown.
 * @param deleteAfter  the end of the retention; {@code null} while the user profile exists.
 * @param heldSince    the time since which the deletion is held; {@code null} without a hold.
 * @param holdUrl      the action that sets or lifts the hold.
 * @author klenkes74
 * @since 4.2.0
 */
public record NewsConsentEvidenceRow(String id, String operativeUrl, String operative, String profileUrl, String profile,
                                     String name, String email, String granted, String ended, String declaration,
                                     String language, String languageName, List<String> paragraphs, String deleteAfter,
                                     String heldSince, String holdUrl) {
}
