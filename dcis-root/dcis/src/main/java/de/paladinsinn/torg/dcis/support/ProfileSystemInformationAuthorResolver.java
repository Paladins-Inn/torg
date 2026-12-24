/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.support;

import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationAuthorResolver;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Names the author of a system information message that a REST call writes (ADR-059): the user of the call is found
 * by the pair {@code iss} and {@code sub} of its token, which identifies a user profile (ADR-056). A request with an
 * API key has the issuer and the subject of its profile as claims (ADR-061), so it finds the same user. The author is
 * the name of the profile, exactly as in the web UI; a user without a profile, or with a blank profile name, is named
 * by the name of the login.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "torg.system-information", name = "enabled", havingValue = "true")
public class ProfileSystemInformationAuthorResolver implements SystemInformationAuthorResolver {
    private final OperativeCallerFactory callers;
    private final UserProfileQuery profiles;

    @Override
    public String authorName(final Authentication authentication) {
        var caller = callers.from(authentication);
        return displayName(profiles.findOwn(caller).map(UserProfile::getName).orElse(null), caller.name());
    }

    /**
     * @param profileName the name in the profile; may be {@code null} or blank.
     * @param userName    the user name of the login.
     * @return the profile name if it has text, else the user name.
     */
    public static String displayName(final String profileName, final String userName) {
        return profileName == null || profileName.isBlank() ? userName : profileName;
    }
}
