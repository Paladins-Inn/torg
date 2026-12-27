/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.registry;

import de.paladinsinn.torg.core.events.api.CloudEventType;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.util.ClassUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Finds the classes with {@link CloudEventType} in the configured packages and their sub-packages (ADR-003). The scan
 * is restricted to {@code torg.events.packages}, so it reads no foreign classes and stays fast. Abstract classes and
 * interfaces are skipped.
 */
public final class CloudEventTypeScanner {

    private CloudEventTypeScanner() {
    }

    /**
     * Scans the packages.
     *
     * @param packages    the base packages
     * @param classLoader the class loader of the application
     * @return the annotated concrete classes, sorted by name
     */
    public static List<Class<?>> scan(final Collection<String> packages, final ClassLoader classLoader) {
        ClassPathScanningCandidateComponentProvider provider = new ClassPathScanningCandidateComponentProvider(false) {
            @Override
            protected boolean isCandidateComponent(final AnnotatedBeanDefinition definition) {
                return definition.getMetadata().isIndependent() && definition.getMetadata().isConcrete();
            }
        };
        provider.addIncludeFilter(new AnnotationTypeFilter(CloudEventType.class, false));
        Set<String> names = new LinkedHashSet<>();
        for (String basePackage : packages) {
            for (BeanDefinition candidate : provider.findCandidateComponents(basePackage)) {
                names.add(candidate.getBeanClassName());
            }
        }
        List<Class<?>> classes = new ArrayList<>();
        for (String name : names) {
            classes.add(ClassUtils.resolveClassName(name, classLoader));
        }
        classes.sort(Comparator.comparing(Class::getName));
        return classes;
    }
}
