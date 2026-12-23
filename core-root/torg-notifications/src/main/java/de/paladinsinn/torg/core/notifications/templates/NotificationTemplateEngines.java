/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.resolve.ResourceCodeResolver;

import java.nio.file.Path;

/**
 * Creates the JTE engines of the notifications (T1, ADR-055). It is a Spring bean, so that a test or an application
 * can replace the way the engines are built. It is no engine bean itself: the JTE auto-configuration of an application
 * provides its own {@link TemplateEngine} bean and backs off if another one exists.
 */
public class NotificationTemplateEngines {
    /** The package of the precompiled HTML frame of this module. */
    public static final String FRAME_PACKAGE = "de.paladinsinn.torg.core.notifications.templates.jte";

    private final ClassLoader classLoader;

    /**
     * Creates the factory.
     *
     * @param classLoader the class loader that finds the precompiled templates and the template sources
     */
    public NotificationTemplateEngines(final ClassLoader classLoader) {
        this.classLoader = classLoader;
    }

    /** @return the engine with the precompiled HTML frame of the emails */
    public TemplateEngine frames() {
        return TemplateEngine.createPrecompiled(null, ContentType.Html,
                NotificationTemplateEngines.class.getClassLoader(), FRAME_PACKAGE);
    }

    /**
     * @param packageName the package of the message templates that the application precompiled with
     *                    {@code ContentType.Plain}
     * @return the engine of the precompiled message templates; the native build needs it (ADR-051)
     */
    public TemplateEngine precompiled(final String packageName) {
        return TemplateEngine.createPrecompiled(null, ContentType.Plain, classLoader, packageName);
    }

    /**
     * @param sourceRoot     the class path root of the message templates
     * @param classDirectory the directory for the compiled templates
     * @return an engine that compiles the message templates at runtime, for development and tests on the JVM
     */
    public TemplateEngine runtime(final String sourceRoot, final Path classDirectory) {
        return TemplateEngine.create(new ResourceCodeResolver(sourceRoot, classLoader), classDirectory,
                ContentType.Plain, classLoader);
    }
}
