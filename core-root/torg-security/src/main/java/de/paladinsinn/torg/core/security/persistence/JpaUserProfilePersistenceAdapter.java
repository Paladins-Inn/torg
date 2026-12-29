/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.persistence.history.Revisions;
import de.paladinsinn.torg.core.security.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.ProfileListChoice;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.out.ProfileListKey;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.application.service.FieldEncryption;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Nulls;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * JPA implementation of the {@link UserProfilePersistencePort} (ADR-064). The converter of the entity encrypts email,
 * Discord id, and DriveThruRPG API key; this adapter encrypts the attributes that the profile extensions mark as
 * encrypted (ADR-009) and keeps the stored cipher text of an unchanged encrypted attribute, so a save rewrites only
 * changed attributes.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaUserProfilePersistenceAdapter implements UserProfilePersistencePort {
    private static final Sort BY_NAME = Sort.by(Sort.Order.asc("name").ignoreCase(), Sort.Order.asc("id"));
    private static final char ESCAPE = '\\';

    @NonNull
    private final TorgUserProfileRepository repository;
    @NonNull
    private final UserProfileEntityMapper mapper;
    @NonNull
    private final FieldEncryption encryption;
    @NonNull
    private final ProfileExtensions extensions;
    /** The revisions of the change log (ADR-066), which name the profile that acted. */
    @NonNull
    private final Revisions revisions;

    @Override
    public Optional<UserProfile> findById(final UUID id) {
        return repository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<UserProfile> findByIdentity(final String issuer, final String subject) {
        return repository.findByIssuerAndSubject(issuer, subject).map(this::toDomain);
    }

    @Override
    public Optional<UserProfile> findByUserName(final String userName) {
        return repository.findByUserName(userName).map(this::toDomain);
    }

    @Override
    public Optional<UserProfile> findByDiscordIdDigest(final Collection<String> digests) {
        if (digests.isEmpty()) {
            return Optional.empty();
        }
        return repository.findFirstByDiscordIdDigestIn(digests).map(this::toDomain);
    }

    @Override
    @Transactional
    public Set<String> lockAndReadRoles(final UUID callerId, final UUID profileId) {
        // Two statements: the second one starts after the locks are held and sees what the transactions before stored.
        List<UUID> locked = repository.lockByIds(new HashSet<>(List.of(callerId, profileId)));
        log.trace("Locked user profiles for a change. count={}", locked.size());
        return Set.copyOf(repository.findRolesOfActive(callerId));
    }

    @Override
    public Page<UserProfile> find(final UserProfileFilter filter, final PageRequest request) {
        org.springframework.data.domain.Page<TorgUserProfileEntity> page = repository.findAll(matching(filter),
                org.springframework.data.domain.PageRequest.of(request.page(), request.size(),
                        // The specification orders by the key of the application itself.
                        filter.choice().sorted() ? Sort.unsorted() : BY_NAME));
        return new Page<>(page.getContent().stream().map(this::toDomain).toList(), request.page(), request.size(),
                page.getTotalElements());
    }

    /**
     * @param filter the filter.
     * @return the specification of the profiles that match the filter.
     */
    static Specification<TorgUserProfileEntity> matching(final UserProfileFilter filter) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter.role() != null) {
                predicates.add(builder.equal(root.join("roles"), filter.role()));
            }
            if (filter.text() != null) {
                String pattern = "%" + escaped(filter.text().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(builder.or(
                        builder.like(builder.lower(root.get("userName")), pattern, ESCAPE),
                        builder.like(builder.lower(root.get("name")), pattern, ESCAPE)));
            }
            if (!filter.includeLocked()) {
                predicates.add(builder.isNull(root.get("locked")));
            }
            if (!filter.includeClosed()) {
                predicates.add(builder.isNull(root.get("closedAt")));
            }
            if (filter.publicOnly()) {
                Predicate visible = builder.isTrue(root.get("publiclyVisible"));
                predicates.add(filter.ownProfileId() == null ? visible
                        : builder.or(visible, builder.equal(root.get("id"), filter.ownProfileId())));
            }
            ProfileListChoice choice = filter.choice();
            if (choice.value() != null) {
                Subquery<Integer> matching = query.subquery(Integer.class);
                Root<?> link = matching.from(choice.key().entity());
                predicates.add(builder.exists(matching.select(builder.literal(1)).where(ofProfile(choice.key(), link, root,
                        builder), builder.equal(link.get(choice.key().valueField()), choice.value()))));
            }
            if (choice.sorted() && query.getResultType() == TorgUserProfileEntity.class) {
                query.orderBy(builder.asc(rank(choice, root, query, builder), Nulls.LAST),
                        builder.asc(builder.lower(root.get("name"))), builder.asc(root.get("id")));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    /** The rows of a profile count only while the profile has the role of the key. */
    private static Predicate ofProfile(final ProfileListKey key, final Root<?> link,
                                       final Root<TorgUserProfileEntity> profile, final CriteriaBuilder builder) {
        return builder.and(builder.equal(link.get(key.profileField()), profile.get("id")),
                builder.isMember(key.role(), profile.<Collection<String>>get("roles")));
    }

    /** The place of the first value of a profile in the order of the labels; {@code null} without a value. */
    private static Subquery<Integer> rank(final ProfileListChoice choice, final Root<TorgUserProfileEntity> profile,
                                          final CriteriaQuery<?> query, final CriteriaBuilder builder) {
        Subquery<Integer> rank = query.subquery(Integer.class);
        Root<?> link = rank.from(choice.key().entity());
        CriteriaBuilder.Case<Integer> place = builder.selectCase();
        List<String> order = choice.order();
        for (int index = 0; index < order.size(); index++) {
            place = place.when(builder.equal(link.get(choice.key().valueField()), order.get(index)), index);
        }
        // A value without a label, for example of a deleted faction, comes after the others.
        Expression<Integer> last = builder.literal(order.size());
        return rank.select(builder.min(order.isEmpty() ? last : place.otherwise(last)))
                .where(ofProfile(choice.key(), link, profile, builder));
    }

    private static String escaped(final String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    @Override
    @Transactional
    public UserProfile save(final UserProfile profile) {
        TorgUserProfileEntity entity;
        if (profile.getVersion() == null) {
            entity = mapper.toEntity(profile);
            entity.setAttributes(encrypted(profile.getAttributes(), Map.of()));
            log.debug("Creating user profile. id={}", entity.getId());
        } else {
            entity = repository.findById(profile.getId())
                    .orElseThrow(() -> new ConcurrentChangeException(profile.getId(), profile.getVersion(), null));
            if (!Objects.equals(entity.getVersion(), profile.getVersion())) {
                throw new ConcurrentChangeException(profile.getId(), profile.getVersion(), entity.getVersion());
            }
            mapper.update(profile, entity);
            Map<String, String> attributes = encrypted(profile.getAttributes(), entity.getAttributes());
            entity.getAttributes().clear();
            entity.getAttributes().putAll(attributes);
            log.debug("Updating user profile. id={}", entity.getId());
        }
        return toDomain(repository.saveAndFlush(entity));
    }

    @Override
    @Transactional
    public void recordRolesVerified(final UUID id, final Instant verified) {
        int changed = repository.recordRolesVerified(id, verified);
        log.trace("Recorded the role check of a user profile. id={}, changed={}", id, changed);
    }

    @Override
    @Transactional
    public List<UUID> purge(final Instant now) {
        // The due rows stay locked until the commit, so the deleted rows are exactly the reported ones.
        List<UUID> due = repository.lockPurgeDue(now);
        int purged = due.isEmpty() ? 0 : deleteWithTraces(due);
        log.info("Purged closed user profiles. count={}", purged);
        return List.copyOf(due);
    }

    @Override
    public List<UUID> findPurgeDue(final Instant now) {
        return List.copyOf(repository.findPurgeDue(now));
    }

    @Override
    @Transactional
    public boolean lockIfPurgeDue(final UUID id, final Instant now) {
        // Joins the transaction of the caller: the row stays locked until its commit.
        return repository.lockIfPurgeDue(id, now).isPresent();
    }

    @Override
    @Transactional
    public boolean delete(final UUID id) {
        int deleted = deleteWithTraces(List.of(id));
        log.debug("Deleted a user profile. id={}, deleted={}", id, deleted);
        return deleted > 0;
    }

    /** Deletes the profiles and everything that the change log knows about them (ADR-066), in one transaction. */
    private int deleteWithTraces(final List<UUID> ids) {
        int deleted = repository.deleteByIds(ids);
        int values = repository.deleteAuditRows(ids) + repository.deleteRoleAuditRows(ids);
        log.debug("Deleted the former values of user profiles. rows={}, actions={}", values,
                revisions.removeActors(ids));
        return deleted;
    }

    private UserProfile toDomain(final TorgUserProfileEntity entity) {
        Map<String, String> attributes = new TreeMap<>();
        entity.getAttributes().forEach((name, value) -> attributes.put(name,
                isEncrypted(name) ? encryption.decrypt(value) : value));
        return mapper.toDomain(entity).toBuilder().attributes(attributes).build();
    }

    /**
     * @param plain  the plain attributes of the domain model.
     * @param stored the stored attributes; an unchanged encrypted value keeps its cipher text.
     * @return the attributes to store.
     */
    private Map<String, String> encrypted(final Map<String, String> plain, final Map<String, String> stored) {
        Map<String, String> result = new HashMap<>();
        plain.forEach((name, value) -> {
            if (!isEncrypted(name)) {
                result.put(name, value);
                return;
            }
            String cipherText = stored.get(name);
            result.put(name, cipherText != null && value.equals(encryption.decrypt(cipherText))
                    ? cipherText : encryption.encrypt(value));
        });
        return result;
    }

    private boolean isEncrypted(final String name) {
        return extensions.definition(name).map(ProfileAttributeDefinition::encrypted).orElse(false);
    }
}
