/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import jakarta.persistence.Embeddable;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Reads the audited fields of an entity with field access in the order of their declaration (ADR-066), and turns their
 * values into types of the JDK ({@link FieldChange}).
 */
final class AuditedFields {
    private AuditedFields() {
    }

    /**
     * @param type an audited entity.
     * @return its audited fields: first the ones of the entity itself, then the ones of its super classes.
     */
    static List<Field> of(final Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> current = type; current != Object.class; current = current.getSuperclass()) {
            boolean whole = current.isAnnotationPresent(Audited.class);
            for (Field field : current.getDeclaredFields()) {
                if (whole && isAudited(field) || field.isAnnotationPresent(Audited.class)) {
                    ReflectionUtils.makeAccessible(field);
                    fields.add(field);
                }
            }
        }
        return fields;
    }

    private static boolean isAudited(final Field field) {
        return isState(field) && !field.isAnnotationPresent(NotAudited.class)
                && !field.isAnnotationPresent(jakarta.persistence.Id.class)
                && !field.isAnnotationPresent(jakarta.persistence.Version.class);
    }

    /** Neither a constant nor a helper of the entity that is no part of its state. */
    private static boolean isState(final Field field) {
        return !Modifier.isStatic(field.getModifiers()) && !field.isAnnotationPresent(jakarta.persistence.Transient.class);
    }

    /**
     * @param field  an audited field.
     * @param entity the entity; {@code null} for an unknown state.
     * @return the value in types of the JDK; {@code null} if it is empty or the state is unknown.
     */
    static Object read(final Field field, final Object entity) {
        return entity == null ? null : plain(ReflectionUtils.getField(field, entity));
    }

    /** Turns a value into types of the JDK. Collections get a stable order, because the database gives none. */
    static Object plain(final Object value) {
        return switch (value) {
            case null -> null;
            case Enum<?> constant -> constant.name();
            case Map<?, ?> map -> {
                Map<String, Object> result = new TreeMap<>();
                map.forEach((key, entry) -> result.put(String.valueOf(plain(key)), plain(entry)));
                yield result.isEmpty() ? null : result;
            }
            case List<?> list -> list.isEmpty() ? null : list.stream().map(AuditedFields::plain).toList();
            case Collection<?> set -> set.isEmpty() ? null : set.stream().map(AuditedFields::plain)
                    .sorted(Comparator.comparing(String::valueOf)).toList();
            default -> value.getClass().isAnnotationPresent(Embeddable.class) ? embedded(value) : value;
        };
    }

    private static Object embedded(final Object value) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Field field : value.getClass().getDeclaredFields()) {
            if (isState(field)) {
                ReflectionUtils.makeAccessible(field);
                result.put(field.getName(), plain(ReflectionUtils.getField(field, value)));
            }
        }
        return result;
    }
}
