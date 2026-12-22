/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.token;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import de.paladinsinn.drivethru.resource.DriveThruResource;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.io.Serial;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An access token for the DriveThruRPG API.
 *
 * <p>Its key-free {@link #sessionCopy()} is stored in the HTTP session: the fixed {@code serialVersionUID} keeps
 * stored sessions readable across releases (ADR-027).</p>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@Getter
@Setter
@ToString(doNotUseGetters = true, onlyExplicitlyIncluded = true)
public class DrivethruToken extends DriveThruResource {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final int JWT_PARTS = 3;
    private static final Pattern JWT_EXP = Pattern.compile("\"exp\"\\s*:\\s*(\\d{1,12})");

    @JsonProperty("token")
    @JsonAlias("access_token")
    private String accessToken;

    @JsonProperty("refreshToken")
    private String refreshToken;

    @JsonProperty("refreshTokenTTL")
    private Long refreshTokenTTL;

    @JsonIgnore
    private String applicationKey;

    @JsonIgnore
    private final String subject;

    @JsonProperty("customers_id")
    @ToString.Include
    private String customerId;

    @JsonProperty("expires")
    @ToString.Include
    private LocalDateTime expireTime;

    @JsonProperty("server_time")
    private LocalDateTime serverTime;

    @JsonIgnore
    private LocalDateTime localTime;

    @JsonIgnore
    private Long expires;

    /**
     * Creates a new token instance with a fresh local fallback subject identifier.
     *
     * <p>Explicit constructor: Jackson needs it, and it creates a random subject, which Lombok cannot express.
     */
    public DrivethruToken() {
        this(UUID.randomUUID().toString());
    }

    // Explicit constructor: it sets only the final subject; Lombok cannot generate a constructor for a subset of fields.
    private DrivethruToken(final String subject) {
        this.subject = Objects.requireNonNull(subject, "subject");
    }

    /**
     * Creates an independent session-safe copy that preserves identity, bearer/refresh tokens,
     * customer ID, and expiry metadata while stripping {@link #applicationKey} (FR-010, FR-018).
     *
     * @return key-free copy isolated from subsequent mutations on the source token
     */
    public DrivethruToken sessionCopy() {
        DrivethruToken copy = new DrivethruToken(this.subject);
        copy.setAccessToken(this.accessToken);
        copy.setRefreshToken(this.refreshToken);
        copy.setRefreshTokenTTL(this.refreshTokenTTL);
        copy.setCustomerId(this.customerId);
        copy.setExpireTime(this.expireTime);
        copy.setServerTime(this.serverTime);
        copy.setLocalTime(this.localTime);
        copy.setExpires(this.expires);
        return copy;
    }

    /**
     * Returns the value for the {@code Authorization} header of DriveThruRPG API requests.
     *
     * <p>DriveThruRPG expects the bare JWT access token without a {@code "Bearer "} prefix.</p>
     *
     * @return the access token, unchanged
     */
    @JsonIgnore
    public String getBearerToken() {
        return accessToken;
    }

    /**
     * Reads the expiry of the access token from the {@code exp} claim of its JWT payload.
     *
     * <p>The claim is only a scheduling hint for early renewal; the signature is not verified.</p>
     *
     * @return expiry instant, or empty when the access token is missing or not a JWT with a numeric {@code exp}
     */
    public Optional<Instant> accessTokenExpiry() {
        if (accessToken == null) {
            return Optional.empty();
        }
        String[] parts = accessToken.split("\\.");
        if (parts.length != JWT_PARTS) {
            return Optional.empty();
        }
        try {
            String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            Matcher exp = JWT_EXP.matcher(payload);
            return exp.find() ? Optional.of(Instant.ofEpochSecond(Long.parseLong(exp.group(1)))) : Optional.empty();
        } catch (final IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /**
     * Checks whether the refresh token has expired at the given wall-clock instant.
     *
     * @param instant current instant to compare against {@link #refreshTokenTTL} (Unix epoch seconds)
     * @return {@code true} when {@code refreshTokenTTL} is set and {@code instant} is at or past expiry
     */
    @JsonIgnore
    public boolean isRefreshTokenExpiredAt(final Instant instant) {
        return refreshTokenTTL != null && instant.getEpochSecond() >= refreshTokenTTL;
    }
}
