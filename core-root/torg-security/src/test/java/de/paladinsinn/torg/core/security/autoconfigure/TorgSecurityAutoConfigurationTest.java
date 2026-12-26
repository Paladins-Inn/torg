/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.domain.AttributeAccess;
import de.paladinsinn.torg.core.security.domain.AttributeType;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The beans of {@link TorgSecurityAutoConfiguration} that turn the configuration into domain objects: the profile
 * extensions of {@code torg.security.profile.extensions} and the fail-fast check of the current encryption key.
 */
class TorgSecurityAutoConfigurationTest {

    private final TorgSecurityAutoConfiguration configuration = new TorgSecurityAutoConfiguration();

    @Test
    void theExtensionsOfTheConfigurationBecomeAttributeDefinitions() {
        TorgSecurityProperties properties = new TorgSecurityProperties();
        TorgSecurityProperties.Extension extension = new TorgSecurityProperties.Extension();
        extension.setName("faction");
        extension.setType(" enum ");
        extension.setValues(List.of("syn-a", "syn-b"));
        extension.setRequired(true);
        extension.setVisibility("public");
        extension.setEditableBy("admin");
        properties.getProfile().getExtensions().add(extension);

        List<ProfileAttributeDefinition> definitions =
                configuration.torgUserProfilePolicy(properties).extensions().definitions();

        assertThat(definitions).singleElement().satisfies(definition -> {
            assertThat(definition.name()).isEqualTo("faction");
            assertThat(definition.type()).isEqualTo(AttributeType.ENUM);
            assertThat(definition.values()).containsExactly("syn-a", "syn-b");
            assertThat(definition.required()).isTrue();
            assertThat(definition.visibility()).isEqualTo(AttributeAccess.PUBLIC);
            assertThat(definition.editableBy()).isEqualTo(AttributeAccess.ADMIN);
        });
    }

    @Test
    void theStartFailsWithoutACurrentEncryptionKey() {
        TorgEncryptionProperties missing = new TorgEncryptionProperties();
        TorgEncryptionProperties blank = new TorgEncryptionProperties();
        blank.setCurrentKey("  ");

        assertThatThrownBy(() -> configuration.torgFieldEncryption(missing))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("torg.encryption.current-key");
        assertThatThrownBy(() -> configuration.torgApiKeyDigest(blank, new TorgSecurityProperties()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("torg.encryption.current-key");
    }
}
