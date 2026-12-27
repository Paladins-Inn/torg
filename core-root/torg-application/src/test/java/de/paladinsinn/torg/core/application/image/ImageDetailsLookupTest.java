/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The lookup of the size and the framing of an image without its data (ADR-042). */
class ImageDetailsLookupTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final Image IMAGE = Image.builder().id(ID).width(4).height(3).build();

    @Test
    void aPortWithoutAnOwnLookupReadsTheWholeImage() {
        ImageQuery query = id -> Optional.of(IMAGE).filter(image -> image.getId().equals(id));

        assertThat(query.findDetails(ID)).containsSame(IMAGE);
        assertThat(query.findDetails(UUID.randomUUID())).isEmpty();
    }

    @Test
    void theServiceAsksTheDetailsOfThePersistence() {
        ImagePersistencePort whole = new Store() {
            @Override
            public Optional<Image> findById(final UUID id) {
                return Optional.of(IMAGE);
            }
        };
        ImagePersistencePort details = new Store() {
            @Override
            public Optional<Image> findById(final UUID id) {
                throw new AssertionError("The data is not needed.");
            }

            @Override
            public Optional<Image> findDetails(final UUID id) {
                return Optional.of(IMAGE);
            }
        };

        assertThat(service(whole).findDetails(ID)).containsSame(IMAGE);
        assertThat(service(details).findDetails(ID)).containsSame(IMAGE);
    }

    private static ImageService service(final ImagePersistencePort persistence) {
        return new ImageService(persistence, new ImagePolicy(), Clock.systemUTC());
    }

    private abstract static class Store implements ImagePersistencePort {
        @Override
        public Image save(final Image image) {
            return image;
        }

        @Override
        public void deleteById(final UUID id) {
            // nothing to delete
        }

        @Override
        public int replaceOwner(final String owner, final String replacement) {
            return 0;
        }
    }
}
