/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The lookup of the size and the framing of several images at once (ADR-042). */
class ImageAllDetailsLookupTest {
    private static final UUID FIRST = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID SECOND = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID MISSING = UUID.fromString("00000000-0000-4000-8000-000000000003");

    private static Optional<Image> stored(final UUID id) {
        return MISSING.equals(id) ? Optional.empty() : Optional.of(Image.builder().id(id).width(4).height(3).build());
    }

    @Test
    void aQueryWithoutAnOwnLookupReadsEachStoredImage() {
        ImageQuery query = ImageAllDetailsLookupTest::stored;

        assertThat(query.findAllDetails(List.of(FIRST, MISSING, SECOND))).extracting(Image::getId)
                .containsExactly(FIRST, SECOND);
        assertThat(query.findAllDetails(List.of())).isEmpty();
    }

    @Test
    void theServiceAsksThePersistence() {
        ImagePersistencePort single = new Store();
        ImagePersistencePort together = new Store() {
            @Override
            public Optional<Image> findById(final UUID id) {
                throw new AssertionError("One lookup reads all images.");
            }

            @Override
            public List<Image> findAllDetails(final Collection<UUID> ids) {
                return ids.stream().map(id -> Image.builder().id(id).build()).toList();
            }
        };

        assertThat(service(single).findAllDetails(List.of(FIRST, MISSING))).extracting(Image::getId)
                .containsExactly(FIRST);
        assertThat(service(together).findAllDetails(List.of(FIRST, SECOND))).extracting(Image::getId)
                .containsExactly(FIRST, SECOND);
    }

    private static ImageService service(final ImagePersistencePort persistence) {
        return new ImageService(persistence, new ImagePolicy(), Clock.systemUTC());
    }

    private static class Store implements ImagePersistencePort {
        @Override
        public Image save(final Image image) {
            return image;
        }

        @Override
        public Optional<Image> findById(final UUID id) {
            return stored(id);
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
