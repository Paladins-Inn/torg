/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort;
import de.paladinsinn.torg.codex.data.model.EditorialIdentity;
import de.paladinsinn.torg.codex.data.repository.editorial.EditorialIdentityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Maps verified OIDC principals to local editor UUIDs and maintains their unique display names (FR-017, FR-018).
 * Issuer, subject and display names are never logged.
 */
@Repository
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@RequiredArgsConstructor
public class JpaEditorialIdentityAdapter implements EditorialIdentityPort {
    private static final int MAX_ATTEMPTS = 3;
    /** Audit target category of editor identities; display names are never audited, only the change itself. */
    private static final String AUDIT_CATEGORY = "editor";
    private static final String RENAME_ACTION = "rename";
    private final EditorialIdentityRepository identities;
    private final JpaEditorialAuditAdapter audit;

    @Override
    public Optional<UUID> resolveActive(String verifiedIssuer, String verifiedSubject, String preferredUsername) {
        if (verifiedIssuer == null || verifiedIssuer.isBlank() || verifiedSubject == null || verifiedSubject.isBlank()) {
            throw new IllegalArgumentException("Verified editorial identity required");
        }
        var identity = identities.findByIssuerAndSubject(verifiedIssuer, verifiedSubject)
                .orElseGet(() -> create(verifiedIssuer, verifiedSubject, preferredUsername));
        return identity.getClosedAt() == null ? Optional.of(identity.getId()) : Optional.empty();
    }

    @Override
    public Optional<String> displayName(UUID editor) {
        return identities.findById(editor).map(EditorialIdentity::getDisplayName);
    }

    @Override
    public List<Editor> active() {
        return identities.findAllByClosedAtIsNullOrderByDisplayNameAscIdAsc().stream()
                .map(identity -> new Editor(identity.getId(), identity.getDisplayName())).toList();
    }

    /**
     * Stores the name and its metadata-only audit entry in one transaction; the unique constraint
     * {@code uq_editorial_identity_display_name} rejects a duplicate and rolls both back.
     */
    @Override
    @Transactional
    public boolean rename(UUID actor, UUID editor, String displayName) {
        var identity = identities.findById(editor).filter(candidate -> candidate.getClosedAt() == null);
        if (identity.isEmpty()) {
            return false;
        }
        if (displayName.equals(identity.get().getDisplayName())) {
            return true;
        }
        identity.get().setDisplayName(displayName);
        try {
            identities.saveAndFlush(identity.get());
        } catch (DataIntegrityViolationException taken) {
            throw new DuplicateDisplayNameException();
        }
        audit.append(actor, AUDIT_CATEGORY, editor, RENAME_ACTION, 0L);
        return true;
    }

    private EditorialIdentity create(String issuer, String subject, String preferredUsername) {
        DataIntegrityViolationException conflict = null;
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            try {
                return identities.saveAndFlush(new EditorialIdentity(issuer, subject,
                        initialDisplayName(issuer, subject, preferredUsername)));
            } catch (DataIntegrityViolationException ex) {
                // A simultaneous first login may have committed the identity or the same display name first.
                // saveAndFlush's repository transaction has already rolled back.
                var existing = identities.findByIssuerAndSubject(issuer, subject);
                if (existing.isPresent()) {
                    return existing.get();
                }
                conflict = ex;
            }
        }
        throw conflict;
    }

    private String initialDisplayName(String issuer, String subject, String preferredUsername) {
        String qualifier = " (" + issuer + ")";
        if (preferredUsername != null && !preferredUsername.isBlank()) {
            String name = preferredUsername.strip();
            if (!identities.existsByDisplayName(name)) {
                return name;
            }
            if (!identities.existsByDisplayName(name + qualifier)) {
                return name + qualifier;
            }
        }
        String fallback = subject + qualifier;
        // Unique per (issuer, subject) unless an editor chose exactly this name; then number it.
        String candidate = fallback;
        for (int i = 2; identities.existsByDisplayName(candidate); i++) {
            candidate = fallback + " " + i;
        }
        return candidate;
    }
}
