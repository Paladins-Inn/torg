/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.security;

import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.drivethru.products.OwnedProduct;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static de.paladinsinn.security.SecurityTestFixtures.CORE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link DriveThruUserService} current-user resolution from the {@code SecurityContext}.
 */
class DriveThruUserServiceTest {

    private static final int PAGE = 2;
    private static final int PAGE_SIZE = 25;
    private static final int PRODUCT_ID = 4711;

    private final DriveThruRPGService driveThruRPGService = mock(DriveThruRPGService.class);
    private final DriveThruUserService subject = new DriveThruUserService(driveThruRPGService);

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void noCurrentUserWithoutAuthentication() {
        assertThat(subject.getCurrentUser()).isEmpty();
        assertThatThrownBy(subject::requireCurrentUser)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No authenticated DriveThruRPG user");
        assertThatThrownBy(subject::getOwnedProductIds).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(driveThruRPGService);
    }

    @Test
    void noCurrentUserForForeignAuthenticationType() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("user", null, "ROLE_x"));

        assertThat(subject.getCurrentUser()).isEmpty();
    }

    @Test
    void noCurrentUserForUnauthenticatedApiKeyToken() {
        SecurityContextHolder.getContext().setAuthentication(ApiKeyAuthenticationToken.unauthenticated("raw-key"));

        assertThat(subject.getCurrentUser()).isEmpty();
    }

    @Test
    void noCurrentUserForAuthenticatedTokenWithRawKeyPrincipal() {
        ApiKeyAuthenticationToken forged = ApiKeyAuthenticationToken.unauthenticated("raw-key");
        forged.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(forged);

        assertThat(subject.getCurrentUser()).isEmpty();
    }

    @Test
    void delegatesToDriveThruWithCurrentUsersToken() throws NoValidTokenException {
        ApiKeyAuthenticationToken authentication = SecurityTestFixtures.authenticated(CORE);
        DriveThruUserDetails details = (DriveThruUserDetails) authentication.getPrincipal();
        SecurityContextHolder.getContext().setAuthentication(authentication);
        OwnedProduct product = mock(OwnedProduct.class);
        when(driveThruRPGService.getIdsOfOwnedProducts(details.token())).thenReturn(List.of(PRODUCT_ID));
        when(driveThruRPGService.getOwnedProducts(details.token(), PAGE, PAGE_SIZE, 1)).thenReturn(List.of(product));

        assertThat(subject.getCurrentUser()).containsSame(details);
        assertThat(subject.requireCurrentUser()).isSameAs(details);
        assertThat(subject.getOwnedProductIds()).containsExactly(PRODUCT_ID);
        assertThat(subject.getOwnedProducts(PAGE, PAGE_SIZE, 1)).containsExactly(product);
    }
}
