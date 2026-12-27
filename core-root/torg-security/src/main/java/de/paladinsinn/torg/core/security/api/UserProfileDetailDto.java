/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A user profile in the REST API (ADR-064). The lean view has id, user name, name, roles, and status; the owner and the
 * admin also see the data of the profile, the admin also the identity and the lifecycle. Absent fields are not sent.
 * The DriveThruRPG key is never sent, only whether one is stored. Timestamps are UTC with the suffix {@code Z}.
 *
 * @param id                    the id.
 * @param userName              the user name of the login.
 * @param name                  the name.
 * @param roles                 the roles of the role catalogue, sorted.
 * @param status                {@code active}, {@code locked}, or {@code closed}.
 * @param version               the version for optimistic locking; owner and admin.
 * @param publiclyVisible       whether the profile is publicly visible; owner and admin.
 * @param timeZone              the time zone of the web UI; owner and admin.
 * @param email                 the email address; owner and admin.
 * @param discordId             the linked Discord id; owner and admin.
 * @param driveThruRpgKeyStored whether a DriveThruRPG key is stored; owner and admin.
 * @param preferredNotificationChannel the preferred notification channel, {@code discord} or {@code email}; absent
 *                              without a preference; owner and admin (ADR-055).
 * @param attributes            the visible attributes of the profile extensions; owner and admin.
 * @param created               when the profile was created; owner and admin.
 * @param modified              when the profile was changed last; owner and admin.
 * @param issuer                the OpenID Connect issuer; admin.
 * @param subject               the OpenID Connect subject; admin.
 * @param locked                when the profile was locked; admin.
 * @param closedAt              when the account was closed; admin.
 * @param purgeAfter            when the closed account is purged; admin.
 * @param retentionHold         whether the account is kept beyond its purge time; admin.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@SuppressWarnings("java:S107") // the fields of the resource
public record UserProfileDetailDto(UUID id, String userName, String name, List<String> roles, String status,
                                   Long version, Boolean publiclyVisible, String timeZone, String email,
                                   String discordId, Boolean driveThruRpgKeyStored,
                                   String preferredNotificationChannel, Map<String, String> attributes,
                                   String created, String modified, String issuer, String subject, String locked,
                                   String closedAt, String purgeAfter, Boolean retentionHold) {
}
