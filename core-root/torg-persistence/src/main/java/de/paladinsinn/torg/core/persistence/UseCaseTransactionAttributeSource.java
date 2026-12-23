/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.interceptor.RuleBasedTransactionAttribute;
import org.springframework.transaction.interceptor.TransactionAttribute;
import org.springframework.transaction.interceptor.TransactionAttributeSource;
import org.springframework.util.ClassUtils;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Decides the transaction of a use-case method from the driving port that declares it, so that the use-case classes
 * need no framework annotation (ADR-049, ADR-005). A method that a port with a read-write suffix declares runs in a
 * read-write transaction. A method that only ports with a read-only suffix declare runs in a read-only transaction.
 * Other methods run without a transaction of their own.
 *
 * <p>The reads of a command therefore run in the read-write transaction of the command and use the primary database,
 * and a read-only query uses the read-only database. A use case that loads state, checks it, and saves it never decides
 * on the state of a replica.
 */
public class UseCaseTransactionAttributeSource implements TransactionAttributeSource {
    private final List<String> servicePackages;
    private final List<String> readOnlySuffixes;
    private final List<String> readWriteSuffixes;
    private final ConcurrentMap<CacheKey, Optional<TransactionAttribute>> attributes = new ConcurrentHashMap<>();

    /**
     * Creates the source from the settings.
     *
     * @param properties the packages and the suffixes
     */
    public UseCaseTransactionAttributeSource(final UseCaseTransactionProperties properties) {
        this.servicePackages = properties.servicePackages();
        this.readOnlySuffixes = properties.readOnlySuffixes();
        this.readWriteSuffixes = properties.readWriteSuffixes();
    }

    @Override
    public boolean isCandidateClass(final Class<?> targetClass) {
        String name = targetClass.getPackageName();
        return servicePackages.stream().anyMatch(pack -> name.equals(pack) || name.startsWith(pack + "."));
    }

    @Override
    public TransactionAttribute getTransactionAttribute(final Method method, final Class<?> targetClass) {
        Class<?> target = targetClass != null ? targetClass : method.getDeclaringClass();
        if (!isCandidateClass(target)) {
            return null;
        }
        return attributes.computeIfAbsent(new CacheKey(method, target), key -> Optional.ofNullable(resolve(key)))
                .orElse(null);
    }

    private TransactionAttribute resolve(final CacheKey key) {
        boolean readOnly = false;
        boolean readWrite = false;
        for (Class<?> port : ClassUtils.getAllInterfacesForClass(key.target())) {
            if (ClassUtils.hasMethod(port, key.method().getName(), key.method().getParameterTypes())) {
                readOnly |= endsWithAny(port.getSimpleName(), readOnlySuffixes);
                readWrite |= endsWithAny(port.getSimpleName(), readWriteSuffixes);
            }
        }
        if (!readOnly && !readWrite) {
            return null;
        }
        RuleBasedTransactionAttribute attribute = new RuleBasedTransactionAttribute();
        attribute.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
        attribute.setReadOnly(!readWrite);
        return attribute;
    }

    private static boolean endsWithAny(final String name, final List<String> suffixes) {
        return suffixes.stream().anyMatch(name::endsWith);
    }

    private record CacheKey(Method method, Class<?> target) {
    }
}
