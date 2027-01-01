/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.drivethru.DriveThruLibrarySnapshot;
import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.drivethru.LibraryLoadCoordinator;
import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.security.SecurityTestFixtures.AYSLE;
import static de.paladinsinn.security.SecurityTestFixtures.CORE;
import static de.paladinsinn.security.SecurityTestFixtures.CUSTOMER_ID;
import static de.paladinsinn.security.SecurityTestFixtures.names;
import static de.paladinsinn.security.SecurityTestFixtures.token;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link DriveThruAuthenticationProvider}: ownership resolution into {@code ROLE_<codex-id>}
 * authorities, key-free session tokens, and sanitized observation outcomes.
 */
class DriveThruAuthenticationProviderTest {

    private static final String API_KEY = "secret-api-key";
    private static final int CORE_PRODUCT = 101;
    private static final int AYSLE_PRODUCT = 202;
    private static final int UNKNOWN_PRODUCT = 303;
    private static final Instant LOADED_AT = Instant.parse("2026-12-12T10:00:00Z");

    private final DriveThruRPGService driveThruRPGService = mock(DriveThruRPGService.class);
    private final CatalogReferenceQuery catalogReferenceQuery = mock(CatalogReferenceQuery.class);
    private final SecurityObservationRecorder recorder = new SecurityObservationRecorder();
    private DriveThruAuthenticationProvider subject;

    @BeforeEach
    void setUp() {
        subject = new DriveThruAuthenticationProvider(driveThruRPGService, catalogReferenceQuery);
        subject.setObservationRegistry(recorder.registry());
    }

    @AfterEach
    void verifyNoContextLeak() {
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        SecurityContextHolder.clearContext();
    }

    @Test
    void supportsOnlyApiKeyTokens() {
        assertThat(subject.supports(ApiKeyAuthenticationToken.class)).isTrue();
        assertThat(subject.supports(UsernamePasswordAuthenticationToken.class)).isFalse();
        assertThat(subject.supports(TestingAuthenticationToken.class)).isFalse();
    }

    @Test
    void ownerReceivesDistinctPublicationRolesAndKeyFreeToken() throws NoValidTokenException {
        DrivethruToken upstream = token(CUSTOMER_ID);
        upstream.setApplicationKey(API_KEY);
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(upstream);
        when(driveThruRPGService.getIdsOfOwnedProducts(upstream))
                .thenReturn(List.of(CORE_PRODUCT, AYSLE_PRODUCT, UNKNOWN_PRODUCT));
        when(catalogReferenceQuery.findPublicationsByProductIds(Set.of(CORE_PRODUCT, AYSLE_PRODUCT, UNKNOWN_PRODUCT)))
                .thenReturn(List.of(reference(CORE), reference(AYSLE), reference(CORE)));

        Authentication result = subject.authenticate(ApiKeyAuthenticationToken.unauthenticated(API_KEY));

        assertThat(result).isInstanceOf(ApiKeyAuthenticationToken.class);
        assertThat(result.isAuthenticated()).isTrue();
        assertThat(result.getCredentials()).isNull();
        assertThat(names(result.getAuthorities()))
                .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook", "ROLE_sourcebook-aysle");
        DriveThruUserDetails details = (DriveThruUserDetails) result.getPrincipal();
        assertThat(details.token()).isNotSameAs(upstream);
        assertThat(details.token().getApplicationKey()).isNull();
        assertThat(details.token().getSubject()).isEqualTo(upstream.getSubject());
        assertThat(recorder.lastOutcome()).isEqualTo("success");
        assertThat(recorder.lastError()).isNull();
    }

    @Test
    void emptyLibraryYieldsOnlyBaseRoleWithoutCatalogLookup() throws NoValidTokenException {
        DrivethruToken upstream = token(CUSTOMER_ID);
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(upstream);
        when(driveThruRPGService.getIdsOfOwnedProducts(upstream)).thenReturn(List.of());

        Authentication result = subject.authenticate(ApiKeyAuthenticationToken.unauthenticated(API_KEY));

        assertThat(names(result.getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER");
        verifyNoInteractions(catalogReferenceQuery);
    }

    @Test
    void coordinatorSnapshotSuppliesProductsAndMissingCustomerId() throws NoValidTokenException {
        LibraryLoadCoordinator coordinator = mock(LibraryLoadCoordinator.class);
        subject.setLibraryLoadCoordinator(coordinator);
        DrivethruToken upstream = token(null);
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(upstream);
        when(coordinator.loadCoordinated(ApiKeyFingerprint.of(API_KEY), upstream))
                .thenReturn(DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT), CUSTOMER_ID, LOADED_AT));
        when(catalogReferenceQuery.findPublicationsByProductIds(Set.of(CORE_PRODUCT)))
                .thenReturn(List.of(reference(CORE)));

        Authentication result = subject.authenticate(ApiKeyAuthenticationToken.unauthenticated(API_KEY));

        assertThat(names(result.getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook");
        assertThat(((DriveThruUserDetails) result.getPrincipal()).getCustomerId()).isEqualTo(CUSTOMER_ID);
        verify(driveThruRPGService, never()).getIdsOfOwnedProducts(any());
    }

    @Test
    void coordinatorKeepsExistingCustomerIdAndToleratesMissingSnapshotCustomer() throws NoValidTokenException {
        LibraryLoadCoordinator coordinator = mock(LibraryLoadCoordinator.class);
        subject.setLibraryLoadCoordinator(coordinator);
        DrivethruToken withCustomer = token(CUSTOMER_ID);
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(withCustomer);
        when(coordinator.loadCoordinated(ApiKeyFingerprint.of(API_KEY), withCustomer))
                .thenReturn(DriveThruLibrarySnapshot.of(List.of(), "other-customer", LOADED_AT));

        Authentication first = subject.authenticate(ApiKeyAuthenticationToken.unauthenticated(API_KEY));

        assertThat(((DriveThruUserDetails) first.getPrincipal()).getCustomerId()).isEqualTo(CUSTOMER_ID);

        DrivethruToken withoutCustomer = token(null);
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(withoutCustomer);
        when(coordinator.loadCoordinated(ApiKeyFingerprint.of(API_KEY), withoutCustomer))
                .thenReturn(DriveThruLibrarySnapshot.of(List.of(), null, LOADED_AT));

        Authentication second = subject.authenticate(ApiKeyAuthenticationToken.unauthenticated(API_KEY));

        assertThat(((DriveThruUserDetails) second.getPrincipal()).getCustomerId()).isNull();
    }

    @Test
    void invalidKeyIsRejectedWithSanitizedObservation() throws NoValidTokenException {
        when(driveThruRPGService.getToken(API_KEY)).thenThrow(new NoValidTokenException(API_KEY));

        assertThatThrownBy(() -> subject.authenticate(ApiKeyAuthenticationToken.unauthenticated(API_KEY)))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid DriveThruRPG API key.");

        assertThat(recorder.lastOutcome()).isEqualTo("rejected");
        assertThat(recorder.lastError()).hasMessage("DriveThruRPG authentication rejected")
                .hasNoCause();
        assertThat(recorder.lastError().getMessage()).doesNotContain(API_KEY);
    }

    @Test
    void expiredTokenDuringLibraryLoadIsRejected() throws NoValidTokenException {
        DrivethruToken upstream = token(CUSTOMER_ID);
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(upstream);
        when(driveThruRPGService.getIdsOfOwnedProducts(upstream)).thenThrow(new NoValidTokenException());

        assertThatThrownBy(() -> subject.authenticate(ApiKeyAuthenticationToken.unauthenticated(API_KEY)))
                .isInstanceOf(BadCredentialsException.class)
                .hasCauseInstanceOf(NoValidTokenException.class);
        assertThat(recorder.lastOutcome()).isEqualTo("rejected");
    }

    @Test
    void upstreamFailureIsRethrownAsErrorOutcome() throws NoValidTokenException {
        IllegalArgumentException failure = new IllegalArgumentException("upstream broke for " + API_KEY);
        when(driveThruRPGService.getToken(API_KEY)).thenThrow(failure);

        assertThatThrownBy(() -> subject.authenticate(ApiKeyAuthenticationToken.unauthenticated(API_KEY)))
                .isSameAs(failure);

        assertThat(recorder.lastOutcome()).isEqualTo("error");
        assertThat(recorder.lastError()).hasMessage("DriveThruRPG authentication error").hasNoCause();
    }

    @Test
    void keepsOriginalTokenWhenSessionCopyIsUnavailable() throws NoValidTokenException {
        DrivethruToken uncopyable = mock(DrivethruToken.class);
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(uncopyable);
        when(driveThruRPGService.getIdsOfOwnedProducts(uncopyable)).thenReturn(List.of());

        Authentication result = subject.authenticate(ApiKeyAuthenticationToken.unauthenticated(API_KEY));

        assertThat(((DriveThruUserDetails) result.getPrincipal()).token()).isSameAs(uncopyable);
    }

    private static CatalogPublicationReference reference(final String codexId) {
        return new CatalogPublicationReference(UUID.nameUUIDFromBytes(codexId.getBytes()), codexId, codexId);
    }
}
