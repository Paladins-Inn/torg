/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.content.image.remote.RemoteImageImportProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Carries the former settings of the image import of the faction images ({@value #LEGACY}) over to the shared import
 * ({@value #CURRENT}, ADR-042), so that a deployment that still sets the former names keeps its limits.
 *
 * <p>The former names are bound like any Spring property: a scalar, a comma-separated list, indexed keys such as
 * {@code blocked-networks[0]}, and environment variables. The blocked networks of both names are merged, so a network
 * that either name blocks stays blocked. Every other former setting applies only if the new name is not set.</p>
 */
@Slf4j
public class LegacyImageImportProperties implements BeanPostProcessor {
    /** The former prefix of the settings. */
    static final String LEGACY = "dcis.factions.images.import";
    /** The prefix of the shared import. */
    static final String CURRENT = "torg.images.remote-import";

    private final Environment environment;

    /**
     * @param environment the environment with the settings.
     */
    public LegacyImageImportProperties(final Environment environment) {
        this.environment = environment;
    }

    @Override
    public Object postProcessAfterInitialization(final Object bean, final String beanName) {
        if (bean instanceof RemoteImageImportProperties properties) {
            merge(properties);
        }
        return bean;
    }

    /**
     * @param properties the bound settings of the shared import; changed in place.
     */
    void merge(final RemoteImageImportProperties properties) {
        Binder binder = Binder.get(environment);
        List<String> legacyNetworks = binder.bind(LEGACY + ".blocked-networks", Bindable.listOf(String.class))
                .orElse(List.of());
        if (!legacyNetworks.isEmpty()) {
            Set<String> networks = new LinkedHashSet<>(properties.getBlockedNetworks());
            networks.addAll(legacyNetworks);
            properties.setBlockedNetworks(new ArrayList<>(networks));
            log.warn("The image import reads blocked networks from the former properties {}.*; use {}.* instead.",
                    LEGACY, CURRENT);
        }
        legacy(binder, "allowed-ports", Bindable.listOf(Integer.class))
                .ifPresent(ports -> properties.setAllowedPorts(new ArrayList<>(ports)));
        legacy(binder, "connect-timeout", Bindable.of(Duration.class)).ifPresent(properties::setConnectTimeout);
        legacy(binder, "read-timeout", Bindable.of(Duration.class)).ifPresent(properties::setReadTimeout);
        legacy(binder, "total-timeout", Bindable.of(Duration.class)).ifPresent(properties::setTotalTimeout);
        legacy(binder, "max-redirects", Bindable.of(Integer.class)).ifPresent(properties::setMaxRedirects);
    }

    /** A former setting that applies because the new name is not set. */
    private <T> Optional<T> legacy(final Binder binder, final String name, final Bindable<T> type) {
        if (binder.bind(CURRENT + "." + name, type).isBound()) {
            return Optional.empty();
        }
        Optional<T> value = Optional.ofNullable(binder.bind(LEGACY + "." + name, type).orElse(null));
        value.ifPresent(found -> log.warn("The image import reads {}.{} from the former properties; use {}.{} instead.",
                LEGACY, name, CURRENT, name));
        return value;
    }
}
