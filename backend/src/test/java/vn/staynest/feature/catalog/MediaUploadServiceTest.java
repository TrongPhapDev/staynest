package vn.staynest.feature.catalog;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import vn.staynest.feature.booking.BookingReadAccess;
import vn.staynest.feature.user.User;

@ExtendWith(MockitoExtension.class)
class MediaUploadServiceTest {
    @Test
    void guestCannotWriteToStorage() {
        var storage = mock(ObjectStorage.class);
        var assets = mock(MediaAssetRepository.class);
        var access = mock(BookingReadAccess.class);
        var manager = mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var actor = new User();
        actor.setRole(User.UserRole.GUEST);
        when(access.actor(false)).thenReturn(actor);
        var service = new MediaUploadService(storage, assets, access, manager);
        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> service.upload(jpeg(), false));
        verifyNoInteractions(storage, assets);
    }

    @Test
    void failedMetadataWriteCompensatesOnlyTheNewObject() {
        var storage = mock(ObjectStorage.class);
        var assets = mock(MediaAssetRepository.class);
        var access = mock(BookingReadAccess.class);
        var manager = mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var actor = new User();
        actor.setId(12L);
        actor.setRole(User.UserRole.PARTNER);
        when(access.actor(false)).thenReturn(actor);
        when(access.actor(true)).thenReturn(actor);
        when(assets.saveAndFlush(any()))
                .thenThrow(new IllegalStateException("fixture database failure"));
        var service = new MediaUploadService(storage, assets, access, manager);
        assertThrows(IllegalStateException.class, () -> service.upload(jpeg(), false));
        var key = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(storage).put(key.capture(), any(), eq("image/jpeg"));
        assertTrue(key.getValue().startsWith("images/"));
        verify(storage).delete(key.getValue());
    }

    @Test
    void invalidFileDoesNotOpenTransactionOrWriteObject() {
        var storage = mock(ObjectStorage.class);
        var assets = mock(MediaAssetRepository.class);
        var access = mock(BookingReadAccess.class);
        var manager = mock(PlatformTransactionManager.class);
        assertThrows(
                vn.staynest.exception.InvalidRequestException.class,
                () ->
                        new MediaUploadService(storage, assets, access, manager)
                                .upload("<script>bad</script>".getBytes(), false));
        verifyNoInteractions(storage, assets, access, manager);
    }

    byte[] jpeg() {
        return new byte[] {(byte) 255, (byte) 216, (byte) 255, 0};
    }
    @Test void userRevokedDuringStorageWriteDoesNotLeaveOwnedMetadata(){
        var storage=mock(ObjectStorage.class);var assets=mock(MediaAssetRepository.class);var access=mock(BookingReadAccess.class);var manager=mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenAnswer(call->new SimpleTransactionStatus());
        var actor=new User();actor.setId(12L);actor.setRole(User.UserRole.PARTNER);
        when(access.actor(false)).thenReturn(actor);
        when(access.actor(true)).thenThrow(new org.springframework.security.access.AccessDeniedException("revoked while uploading"));
        var service=new MediaUploadService(storage,assets,access,manager);
        assertThrows(org.springframework.security.access.AccessDeniedException.class,()->service.upload(jpeg(),false));
        var key=org.mockito.ArgumentCaptor.forClass(String.class);verify(storage).put(key.capture(),any(),eq("image/jpeg"));verify(storage).delete(key.getValue());verifyNoInteractions(assets);
    }
}
