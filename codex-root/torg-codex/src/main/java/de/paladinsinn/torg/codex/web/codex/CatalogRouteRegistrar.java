/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Registers the reader catalog routes from {@link CatalogArea} (allowlist) instead of a catch-all with a list of
 * reserved prefixes: {@code GET /<segment>} to {@link CodexCategoryController} and {@code GET /<segment>/{identifier}}
 * to {@link CodexEntryDetailController} for every slug and alias.
 *
 * <p>New top-level routes (APIs, assets, Swagger UI, ...) therefore never collide with the reader, unknown paths
 * are not counted as reader pages, and the {@code uri} tag of {@code http.server.requests} is a bounded template per
 * category ({@code /spells}, {@code /spells/{identifier}}). A slug that clashes with another route fails the
 * start-up with Spring's ambiguous-mapping error.</p>
 */
@Component
@Slf4j
public class CatalogRouteRegistrar implements SmartInitializingSingleton {

    private static final Method BROWSE = handler(CodexCategoryController.class, "browseCategory",
            MultiValueMap.class, Authentication.class, HttpServletRequest.class, HttpServletResponse.class, Model.class);
    private static final Method DETAIL = handler(CodexEntryDetailController.class, "viewEntryDetail",
            String.class, MultiValueMap.class, Authentication.class, HttpServletRequest.class,
            HttpServletResponse.class, Model.class);

    private final RequestMappingHandlerMapping handlerMapping;
    private final CodexCategoryController categoryController;
    private final CodexEntryDetailController detailController;

    /**
     * @param handlerMapping     the annotation-driven MVC handler mapping
     * @param categoryController handler of the category lists
     * @param detailController   handler of the entry details
     */
    // Explicit constructor: the parameter carries a Spring @Qualifier, which Lombok does not copy.
    public CatalogRouteRegistrar(
            @Qualifier("requestMappingHandlerMapping") final RequestMappingHandlerMapping handlerMapping,
            final CodexCategoryController categoryController,
            final CodexEntryDetailController detailController) {
        this.handlerMapping = handlerMapping;
        this.categoryController = categoryController;
        this.detailController = detailController;
    }

    /**
     * @return the registered path segments (slugs and aliases), sorted
     */
    public static List<String> segments() {
        TreeSet<String> segments = new TreeSet<>();
        for (CatalogArea area : CatalogArea.values()) {
            segments.add(area.slug());
            segments.addAll(area.aliases());
        }
        return new ArrayList<>(segments);
    }

    @Override
    public void afterSingletonsInstantiated() {
        RequestMappingInfo.BuilderConfiguration options = handlerMapping.getBuilderConfiguration();
        List<String> segments = segments();
        for (String segment : segments) {
            handlerMapping.registerMapping(RequestMappingInfo.paths("/" + segment)
                    .methods(RequestMethod.GET).options(options).build(), categoryController, BROWSE);
            handlerMapping.registerMapping(RequestMappingInfo.paths("/" + segment + "/{identifier}")
                    .methods(RequestMethod.GET).options(options).build(), detailController, DETAIL);
        }
        log.atInfo()
                .addKeyValue("routes", segments.size() * 2)
                .log("Reader catalog routes registered");
    }

    private static Method handler(final Class<?> type, final String name, final Class<?>... parameters) {
        try {
            return type.getMethod(name, parameters);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("reader handler " + type.getSimpleName() + "#" + name + " is missing", e);
        }
    }
}
