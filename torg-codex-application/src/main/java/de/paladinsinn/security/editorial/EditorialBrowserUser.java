package de.paladinsinn.security.editorial;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

import java.time.Instant;
import java.util.Collection;

/**
 * The original, non-refreshable access credential is bound to this OIDC login.
 */
final class EditorialBrowserUser extends DefaultOidcUser {
    final String accessToken;
    final Instant deadline;

    EditorialBrowserUser(Collection<? extends GrantedAuthority> roles, OidcIdToken id, String accessToken, Instant deadline) {
        super(roles, id);
        this.accessToken = accessToken;
        this.deadline = deadline;
    }
}
