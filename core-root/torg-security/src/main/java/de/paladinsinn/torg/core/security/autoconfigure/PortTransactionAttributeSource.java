/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.interceptor.RuleBasedTransactionAttribute;
import org.springframework.transaction.interceptor.TransactionAttribute;
import org.springframework.transaction.interceptor.TransactionAttributeSource;
import org.springframework.util.ClassUtils;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Decides the transaction of a use-case method of torg-security from the driving port that declares it (ADR-049), like
 * the use-case transactions of torg-persistence do, but with a fixed list of ports: the use-case classes stay free of
 * framework annotations (ADR-005), and the application does not need to know the packages of torg-security. A method
 * that a read-write port declares runs in a read-write transaction on the primary database; a method that only
 * read-only ports declare, or that a port lists as read-only, runs in a read-only transaction. Other methods run
 * without a transaction of their own.
 */
final class PortTransactionAttributeSource implements TransactionAttributeSource {
    /** The driving ports: {@code true} for a read-only port. */
    private final Map<Class<?>, Boolean> ports;
    /** The read-only methods of read-write ports, by their name. */
    private final Map<Class<?>, Set<String>> readOnlyMethods;
    private final ConcurrentMap<CacheKey, Optional<TransactionAttribute>> attributes = new ConcurrentHashMap<>();

    /**
     * @param ports           the driving ports; {@code true} for a read-only port.
     * @param readOnlyMethods the names of the read-only methods of read-write ports.
     */
    PortTransactionAttributeSource(final Map<Class<?>, Boolean> ports,
                                   final Map<Class<?>, Set<String>> readOnlyMethods) {
        this.ports = Map.copyOf(ports);
        this.readOnlyMethods = Map.copyOf(readOnlyMethods);
    }

    @Override
    public TransactionAttribute getTransactionAttribute(final Method method, final Class<?> targetClass) {
        Class<?> target = targetClass != null ? targetClass : method.getDeclaringClass();
        return attributes.computeIfAbsent(new CacheKey(method, target), key -> Optional.ofNullable(resolve(key)))
                .orElse(null);
    }

    private TransactionAttribute resolve(final CacheKey key) {
        boolean declared = false;
        boolean readWrite = false;
        for (Class<?> port : ClassUtils.getAllInterfacesForClassAsSet(key.target())) {
            Boolean readOnlyPort = ports.get(port);
            if (readOnlyPort != null
                    && ClassUtils.hasMethod(port, key.method().getName(), key.method().getParameterTypes())) {
                declared = true;
                readWrite |= !readOnlyPort
                        && !readOnlyMethods.getOrDefault(port, Set.of()).contains(key.method().getName());
            }
        }
        if (!declared) {
            return null;
        }
        RuleBasedTransactionAttribute attribute = new RuleBasedTransactionAttribute();
        attribute.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
        attribute.setReadOnly(!readWrite);
        return attribute;
    }

    private record CacheKey(Method method, Class<?> target) {
    }
}
