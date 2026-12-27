/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageChange;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.FactionImageStorePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionImageStorePort.StoredImage;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.RemoteImageException;
import de.paladinsinn.torg.dcis.application.port.out.RemoteImagePort;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.domain.model.FactionImagePolicy;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.ByteBuffer;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.FactionEvent;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The use cases of the faction images (ADR-042, ADR-043): rights, upload, import from a URL, attach, keep, remove, the
 * checks of type, size, favicon shape, and alternative text, the history entry, and the deletion of replaced images.
 */
@ExtendWith(MockitoExtension.class)
class FactionImageServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);
    private static final OperativeCaller ORGA = ServiceFixtures.ORGA;
    private static final OperativeCaller ADMIN = new OperativeCaller("test-admin", Set.of("ADMIN"),
            ServiceFixtures.ADMIN_ID);
    private static final String URL = "https://images.example.org/symbol.png";
    private static final UUID FACTION = UUID.fromString("5e000000-0000-4000-8000-0000000000e1");
    private static final UUID OLD = UUID.fromString("5e000000-0000-4000-8000-0000000000e2");
    private static final UUID NEW = UUID.fromString("5e000000-0000-4000-8000-0000000000e3");
    private static final HistoryTextPort TEXTS = (key, arguments) -> key;
    private static final byte[] SQUARE_PNG = png(32, 32);
    private static final byte[] WIDE_PNG = png(64, 32);
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 0, 0};

    @Mock
    private FactionPersistencePort persistence;
    @Mock
    private FactionImageStorePort store;
    @Mock
    private RemoteImagePort remote;
    @Mock
    private ImageReferencePort references;
    @Mock
    private HistoryPersistencePort historyPersistence;

    private ArbitrationFixtures.RecordingEvents events;
    private FactionImageService service;

    @BeforeEach
    void setUp() {
        events = new ArbitrationFixtures.RecordingEvents(
                new HistoryRecorder(historyPersistence, historyPersistence::append, TEXTS, CLOCK));
        service = new FactionImageService(persistence, store, remote, references, new ImagePolicy(1024),
                new FactionImagePolicy(), events, CLOCK);
        lenient().when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static Faction faction() {
        return Faction.builder().id(FACTION).slug("invented-order").name("SYN order").cosm("core-earth")
                .cosmId(Faction.DEFAULT_COSM_ID).created(OffsetDateTime.now(CLOCK).minusDays(1))
                .modified(OffsetDateTime.now(CLOCK).minusDays(1)).build();
    }

    private void stored(final Faction faction) {
        when(persistence.findBySlug("invented-order")).thenReturn(Optional.of(faction));
    }

    @Test
    void requiresAllCollaborators() {
        ImagePolicy images = new ImagePolicy();
        FactionImagePolicy rules = new FactionImagePolicy();
        assertThatNullPointerException().isThrownBy(() -> new FactionImageService(null, store, remote, references,
                images, rules, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new FactionImageService(persistence, null, remote,
                references, images, rules, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new FactionImageService(persistence, store, null,
                references, images, rules, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new FactionImageService(persistence, store, remote, null,
                images, rules, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new FactionImageService(persistence, store, remote,
                references, null, rules, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new FactionImageService(persistence, store, remote,
                references, images, null, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new FactionImageService(persistence, store, remote,
                references, images, rules, null, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new FactionImageService(persistence, store, remote,
                references, images, rules, events, null));
    }

    @Test
    void onlyOrgaAndAdminChangeTheImages() {
        for (OperativeCaller caller : List.of(OperativeCaller.anonymous(),
                new OperativeCaller("test-judge", Set.of("JUDGE")),
                new OperativeCaller("test-handler", Set.of("HANDLER")))) {
            assertThatThrownBy(() -> service.changeImagesBySlug("invented-order",
                    List.of(FactionImageChange.remove(FactionImageKind.LOGO)), null, caller))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        verifyNoInteractions(persistence, store, remote);
    }

    @Test
    void anUploadIsStoredAndBecomesTheImageWithOneHistoryEntry() {
        stored(faction());
        when(store.store(SQUARE_PNG, "test-orga")).thenReturn(NEW);

        Faction result = service.changeImagesBySlug("invented-order",
                List.of(FactionImageChange.upload(FactionImageKind.LOGO, SQUARE_PNG, " SYN logo ")), "SYN text", ORGA);

        assertThat(result.getLogo()).isEqualTo(new FactionImage(NEW, null, "SYN logo"));
        assertThat(result.getModified()).isEqualTo(OffsetDateTime.now(CLOCK));
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(any());
        verify(historyPersistence).append(entry.capture());
        assertThat(entry.getValue().getData()).isEqualTo("SYN text");
        assertThat(entry.getValue().getOwnerId()).isEqualTo(FACTION);
    }

    @Test
    void theFactionIsAlsoFoundByItsId() {
        when(persistence.findById(FACTION)).thenReturn(Optional.of(faction()));

        Faction result = service.changeImages(FACTION, List.of(FactionImageChange.keep(FactionImageKind.SYMBOL,
                "x")), null, ADMIN);

        assertThat(result.getSymbol()).isNull();
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(any());
        verify(historyPersistence).append(entry.capture());
        assertThat(entry.getValue().getData()).isEqualTo("history.default.modified");
    }

    @Test
    void aMissingOrDeletedFactionIsNotFound() {
        when(persistence.findById(FACTION)).thenReturn(Optional.empty());
        when(persistence.findBySlug("invented-order")).thenReturn(Optional.of(faction().delete(CLOCK)));
        List<FactionImageChange> changes = List.of(FactionImageChange.remove(FactionImageKind.LOGO));

        assertThatThrownBy(() -> service.changeImages(FACTION, changes, null, ORGA))
                .isInstanceOf(FactionNotFoundException.class);
        assertThatThrownBy(() -> service.changeImagesBySlug("invented-order", changes, null, ORGA))
                .isInstanceOf(FactionNotFoundException.class);
    }

    @Test
    void anImportDownloadsOnceBeforeTheFactionIsReadAndKeepsTheSourceUrl() {
        stored(faction());
        when(remote.fetch(URL)).thenReturn(JPEG);
        when(store.store(JPEG, "test-orga")).thenReturn(NEW);

        Faction result = service.changeImagesBySlug("invented-order",
                List.of(FactionImageChange.importFrom(FactionImageKind.SYMBOL, URL, "SYN symbol")), null, ORGA);

        assertThat(result.getSymbol()).isEqualTo(new FactionImage(NEW, URL, "SYN symbol"));
        InOrder order = inOrder(remote, persistence, store);
        order.verify(remote).fetch(URL);
        order.verify(persistence).findBySlug("invented-order");
        order.verify(store).store(JPEG, "test-orga");
    }

    @Test
    void anImportUrlThatIsNoHttpsUrlIsNeverLoaded() {
        stored(faction());

        assertThatThrownBy(() -> service.changeImagesBySlug("invented-order",
                List.of(FactionImageChange.importFrom(FactionImageKind.LOGO, "http://10.0.0.1/x.png", null)), null,
                ORGA))
                .isInstanceOfSatisfying(InvalidFactionException.class, e -> assertThat(e.violationCodes())
                        .containsExactly(Violation.of("logo", Violation.IMAGE_IMPORT_FORBIDDEN,
                                "http://10.0.0.1/x.png")));
        verifyNoInteractions(remote);
        verify(persistence, never()).save(any());
    }

    @Test
    void aFailedImportBecomesAViolationOfTheField() {
        stored(faction());
        when(remote.fetch(anyString())).thenAnswer(invocation -> {
            String url = invocation.getArgument(0);
            throw new RemoteImageException(url.contains("forbidden") ? RemoteImageException.Reason.FORBIDDEN
                    : url.contains("large") ? RemoteImageException.Reason.TOO_LARGE
                    : RemoteImageException.Reason.FAILED, "synthetic");
        });

        assertThatThrownBy(() -> service.changeImagesBySlug("invented-order", List.of(
                FactionImageChange.importFrom(FactionImageKind.LOGO, "https://forbidden.example.org/a.png", null),
                FactionImageChange.importFrom(FactionImageKind.FAVICON, "https://large.example.org/a.png", null),
                FactionImageChange.importFrom(FactionImageKind.SYMBOL, "https://down.example.org/a.png", null)),
                null, ORGA))
                .isInstanceOfSatisfying(InvalidFactionException.class, e -> assertThat(e.violationCodes())
                        .containsExactly(
                                Violation.of("logo", Violation.IMAGE_IMPORT_FORBIDDEN,
                                        "https://forbidden.example.org/a.png"),
                                Violation.of("favicon", Violation.IMAGE_INVALID),
                                Violation.of("symbol", Violation.IMAGE_IMPORT_FAILED,
                                        "https://down.example.org/a.png")));
        verify(store, never()).store(any(), any());
    }

    @Test
    void anUploadOrImportPassesTheImagePolicyLikeEveryUpload() {
        stored(faction());
        when(remote.fetch(URL)).thenReturn("<svg/>".getBytes());

        assertThatThrownBy(() -> service.changeImagesBySlug("invented-order", List.of(
                FactionImageChange.upload(FactionImageKind.LOGO, new byte[2048], null),
                FactionImageChange.importFrom(FactionImageKind.SYMBOL, URL, null)), null, ORGA))
                .isInstanceOfSatisfying(InvalidFactionException.class, e -> assertThat(e.violationCodes())
                        .containsExactly(Violation.of("logo", Violation.IMAGE_INVALID),
                                Violation.of("symbol", Violation.IMAGE_INVALID)));
        verify(store, never()).store(any(), any());
    }

    @Test
    void theFaviconIsASquarePng() {
        stored(faction());
        when(store.store(SQUARE_PNG, "test-orga")).thenReturn(NEW);

        assertThatThrownBy(() -> service.changeImagesBySlug("invented-order",
                List.of(FactionImageChange.upload(FactionImageKind.FAVICON, WIDE_PNG, null)), null, ORGA))
                .isInstanceOfSatisfying(InvalidFactionException.class, e -> assertThat(e.violationCodes())
                        .containsExactly(Violation.of("favicon", Violation.FAVICON)));
        assertThatThrownBy(() -> service.changeImagesBySlug("invented-order",
                List.of(FactionImageChange.upload(FactionImageKind.FAVICON, JPEG, null)), null, ORGA))
                .isInstanceOf(InvalidFactionException.class);

        assertThat(service.changeImagesBySlug("invented-order",
                List.of(FactionImageChange.upload(FactionImageKind.FAVICON, SQUARE_PNG, null)), null, ORGA)
                .getFavicon().imageId()).isEqualTo(NEW);
        // A wide PNG is a fine logo.
        when(store.store(WIDE_PNG, "test-orga")).thenReturn(OLD);
        assertThat(service.changeImagesBySlug("invented-order",
                List.of(FactionImageChange.upload(FactionImageKind.LOGO, WIDE_PNG, null)), null, ORGA)
                .getLogo().imageId()).isEqualTo(OLD);
    }

    @Test
    void anAlternativeTextAndTheHistoryTextHaveLimits() {
        stored(faction());
        String tooLong = "a".repeat(FactionImagePolicy.ALT_MAX_LENGTH + 1);

        assertThatThrownBy(() -> service.changeImagesBySlug("invented-order", List.of(
                FactionImageChange.keep(FactionImageKind.LOGO, tooLong),
                FactionImageChange.remove(FactionImageKind.SYMBOL)), "b".repeat(6000), ORGA))
                .isInstanceOfSatisfying(InvalidFactionException.class, e -> assertThat(e.violationCodes())
                        .extracting(Violation::field).containsExactlyInAnyOrder("historyEntry", "logoAlt"));
    }

    @Test
    void anEarlierUploadIsAttachedOnlyIfTheCallerUploadedIt() {
        stored(faction());
        UUID foreign = UUID.randomUUID();
        UUID missing = UUID.randomUUID();
        when(store.find(NEW)).thenReturn(Optional.of(new StoredImage("test-orga", SQUARE_PNG)));
        when(store.find(foreign)).thenReturn(Optional.of(new StoredImage("test-other", SQUARE_PNG)));
        when(store.find(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.changeImagesBySlug("invented-order", List.of(
                FactionImageChange.attach(FactionImageKind.LOGO, foreign, null),
                FactionImageChange.attach(FactionImageKind.FAVICON, missing, null),
                FactionImageChange.attach(FactionImageKind.SYMBOL, null, null)), null, ORGA))
                .isInstanceOfSatisfying(InvalidFactionException.class, e -> assertThat(e.violationCodes())
                        .containsExactly(Violation.of("logo", Violation.IMAGE_FOREIGN),
                                Violation.of("favicon", Violation.IMAGE_UNKNOWN),
                                Violation.of("symbol", Violation.REQUIRED)));

        Faction result = service.changeImagesBySlug("invented-order",
                List.of(FactionImageChange.attach(FactionImageKind.FAVICON, NEW, "SYN icon")), null, ORGA);
        assertThat(result.getFavicon()).isEqualTo(new FactionImage(NEW, null, "SYN icon"));
        verify(store, never()).store(any(), any());
    }

    @Test
    void keepChangesTheAlternativeTextAndRemoveDropsTheImage() {
        stored(faction().withImage(FactionImageKind.LOGO, new FactionImage(OLD, URL, "old"), CLOCK)
                .withImage(FactionImageKind.SYMBOL, new FactionImage(NEW, null, "symbol"), CLOCK));
        when(references.isReferenced("/images/" + NEW)).thenReturn(false);

        Faction result = service.changeImagesBySlug("invented-order", List.of(
                FactionImageChange.keep(FactionImageKind.LOGO, "SYN new alt"),
                FactionImageChange.remove(FactionImageKind.SYMBOL)), null, ORGA);

        assertThat(result.getLogo()).isEqualTo(new FactionImage(OLD, URL, "SYN new alt"));
        assertThat(result.getSymbol()).isNull();
        verify(store).delete(NEW, "test-orga");
        verify(store, never()).delete(eq(OLD), any());
    }

    @Test
    void aReplacedImageIsDeletedOnlyIfNoDataObjectUsesItAnymore() {
        stored(faction().withImage(FactionImageKind.LOGO, new FactionImage(OLD, null, null), CLOCK)
                .withImage(FactionImageKind.FAVICON, new FactionImage(NEW, null, null), CLOCK));
        UUID another = UUID.randomUUID();
        when(store.store(SQUARE_PNG, "test-orga")).thenReturn(another);
        when(references.isReferenced("/images/" + OLD)).thenReturn(true);

        service.changeImagesBySlug("invented-order", List.of(
                FactionImageChange.upload(FactionImageKind.LOGO, SQUARE_PNG, null),
                FactionImageChange.keep(FactionImageKind.FAVICON, null)), null, ORGA);

        verify(store, never()).delete(any(), any());
    }

    @Test
    void aLaterChangeOfTheSameImageReplacesAnEarlierOne() {
        stored(faction().withImage(FactionImageKind.LOGO, new FactionImage(OLD, null, "keep me"), CLOCK));

        Faction result = service.changeImagesBySlug("invented-order", List.of(
                FactionImageChange.remove(FactionImageKind.LOGO),
                FactionImageChange.keep(FactionImageKind.LOGO, "keep me")), null, ORGA);

        assertThat(result.getLogo()).isEqualTo(new FactionImage(OLD, null, "keep me"));
        verify(store, never()).delete(any(), any());
    }

    @Test
    void aChangeComparesItsContent() {
        FactionImageChange upload = FactionImageChange.upload(FactionImageKind.LOGO, new byte[]{1, 2}, "a");

        assertThat(upload).isEqualTo(FactionImageChange.upload(FactionImageKind.LOGO, new byte[]{1, 2}, "a"))
                .hasSameHashCodeAs(FactionImageChange.upload(FactionImageKind.LOGO, new byte[]{1, 2}, "a"))
                .isNotEqualTo(FactionImageChange.upload(FactionImageKind.LOGO, new byte[]{1, 3}, "a"))
                .isNotEqualTo(FactionImageChange.upload(FactionImageKind.SYMBOL, new byte[]{1, 2}, "a"))
                .isNotEqualTo(FactionImageChange.upload(FactionImageKind.LOGO, new byte[]{1, 2}, "b"))
                .isNotEqualTo(FactionImageChange.keep(FactionImageKind.LOGO, "a"))
                .isNotEqualTo("upload");
        assertThat(FactionImageChange.importFrom(FactionImageKind.LOGO, URL, null))
                .isNotEqualTo(FactionImageChange.importFrom(FactionImageKind.LOGO, URL + "x", null));
        assertThat(FactionImageChange.attach(FactionImageKind.LOGO, NEW, null))
                .isNotEqualTo(FactionImageChange.attach(FactionImageKind.LOGO, OLD, null));
        assertThat(upload.toString()).contains("size=2").doesNotContain("[B");
        assertThat(FactionImageChange.remove(FactionImageKind.LOGO).toString()).contains("size=0");
        assertThatNullPointerException().isThrownBy(() -> new FactionImageChange(null,
                FactionImageChange.Action.KEEP, null, null, null, null));
        assertThatNullPointerException().isThrownBy(() -> new FactionImageChange(FactionImageKind.LOGO, null, null,
                null, null, null));
    }

    @Test
    void aStoredImageComparesItsContent() {
        StoredImage image = new StoredImage("test-orga", new byte[]{1});

        assertThat(image).isEqualTo(new StoredImage("test-orga", new byte[]{1}))
                .hasSameHashCodeAs(new StoredImage("test-orga", new byte[]{1}))
                .isNotEqualTo(new StoredImage("test-other", new byte[]{1}))
                .isNotEqualTo(new StoredImage("test-orga", new byte[]{2}))
                .isNotEqualTo("image");
        assertThat(image.toString()).isEqualTo("StoredImage(owner=test-orga, size=1)");
        assertThat(new StoredImage(null, null).toString()).contains("size=0");
    }

    @Test
    void theRemoteExceptionKeepsItsReasonAndCause() {
        IllegalStateException cause = new IllegalStateException("x");
        RemoteImageException exception = new RemoteImageException(RemoteImageException.Reason.FAILED, "m", cause);

        assertThat(exception.getReason()).isEqualTo(RemoteImageException.Reason.FAILED);
        assertThat(exception.getCause()).isSameAs(cause);
        assertThat(exception.getMessage()).isEqualTo("m");
    }

    @Test
    void theSourceUrlIsStoredAndShownWithoutCredentialsQueryAndFragment() {
        stored(faction());
        String signed = "https://images.example.org/symbol.png?token=SECRET#part";
        when(remote.fetch(signed)).thenReturn(JPEG);
        when(store.store(JPEG, "test-orga")).thenReturn(NEW);

        Faction result = service.changeImagesBySlug("invented-order",
                List.of(FactionImageChange.importFrom(FactionImageKind.SYMBOL, signed, null)), null, ORGA);

        assertThat(result.getSymbol().sourceUrl()).isEqualTo("https://images.example.org/symbol.png");
        verify(remote).fetch(signed);
        assertThat(FactionImageChange.importFrom(FactionImageKind.SYMBOL, signed, null).toString())
                .doesNotContain("SECRET").contains("https://images.example.org/symbol.png");
    }

    @Test
    void aViolationOfAnImportNeverShowsTheQuery() {
        stored(faction());
        String signed = "https://down.example.org/a.png?token=SECRET";
        when(remote.fetch(signed)).thenThrow(new RemoteImageException(RemoteImageException.Reason.FAILED, "x"));

        assertThatThrownBy(() -> service.changeImagesBySlug("invented-order",
                List.of(FactionImageChange.importFrom(FactionImageKind.LOGO, signed, null)), null, ORGA))
                .isInstanceOfSatisfying(InvalidFactionException.class, e -> assertThat(e.violationCodes())
                        .containsExactly(Violation.of("logo", Violation.IMAGE_IMPORT_FAILED,
                                "https://down.example.org/a.png")));
    }

    /** The signature and header chunk of a PNG image of the given size. */
    private static byte[] png(final int width, final int height) {
        return ByteBuffer.allocate(33).put(new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'})
                .putInt(13).put(new byte[]{'I', 'H', 'D', 'R'}).putInt(width).putInt(height).array();
    }

    // ---- domain events (ADR-053): no use case skips its event ----

    @Test
    void changeImagesBySlugPublishesAnUpdatedEventWithTheStateAfterTheChange() {
        stored(faction());
        when(store.store(SQUARE_PNG, "test-orga")).thenReturn(NEW);

        Faction result = service.changeImagesBySlug("invented-order",
                List.of(FactionImageChange.upload(FactionImageKind.LOGO, SQUARE_PNG, "SYN logo")), " SYN text ", ORGA);

        FactionEvent event = EventAsserts.assertEvent(events.single(FactionEvent.class), DcisChange.UPDATED,
                ServiceFixtures.ORGA_ID, " SYN text ",
                HistoryEntries.change(HistoryOwner.of(result), HistoryAction.MODIFIED));
        assertThat(event.faction()).isEqualTo(result);
        assertThat(event.faction().getLogo()).isEqualTo(new FactionImage(NEW, null, "SYN logo"));
    }

    @Test
    void changeImagesByIdPublishesAnUpdatedEvent() {
        when(persistence.findById(FACTION)).thenReturn(Optional.of(faction()));

        Faction result = service.changeImages(FACTION, List.of(FactionImageChange.keep(FactionImageKind.SYMBOL, "x")),
                null, ADMIN);

        EventAsserts.assertEvent(events.single(FactionEvent.class), DcisChange.UPDATED, ServiceFixtures.ADMIN_ID,
                null, HistoryEntries.change(HistoryOwner.of(result), HistoryAction.MODIFIED));
    }

    @Test
    void aRefusedChangePublishesNoEvent() {
        when(persistence.findById(FACTION)).thenReturn(Optional.empty());
        List<FactionImageChange> changes = List.of(FactionImageChange.remove(FactionImageKind.LOGO));

        assertThatThrownBy(() -> service.changeImages(FACTION, changes, null, ORGA))
                .isInstanceOf(FactionNotFoundException.class);

        assertThat(events.all).isEmpty();
    }
}
