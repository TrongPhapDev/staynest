package vn.staynest.feature.catalog;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import vn.staynest.feature.booking.BookingReadAccess;
import vn.staynest.feature.user.User;

import java.util.UUID;

@Service
public class MediaUploadService {
    private final ObjectStorage storage;
    private final MediaAssetRepository assets;
    private final BookingReadAccess access;
    private final TransactionTemplate transaction;

    public MediaUploadService(
            ObjectStorage storage,
            MediaAssetRepository assets,
            BookingReadAccess access,
            PlatformTransactionManager manager) {
        this.storage = storage;
        this.assets = assets;
        this.access = access;
        transaction = new TransactionTemplate(manager);
    }

    public CatalogContentService.Photo upload(byte[] bytes, boolean illustrative) {
        return upload(bytes,illustrative,false);
    }

    public CatalogContentService.Photo uploadAvatar(byte[] bytes) {
        return upload(bytes,false,true);
    }

    private CatalogContentService.Photo upload(byte[] bytes, boolean illustrative, boolean avatar) {
        String type = ImageValidation.contentType(bytes);
        Long owner =
                transaction.execute(
                        status -> {
                            var actor = access.actor(false);
                            if (!avatar && actor.getRole() != User.UserRole.ADMIN
                                    && actor.getRole() != User.UserRole.PARTNER)
                                throw new AccessDeniedException("Không có quyền tải ảnh");
                            return actor.getId();
                        });
        String key = "images/" + UUID.randomUUID();
        storage.put(key, bytes, type);
        try {
            return transaction.execute(
                    status -> {
                        var current=access.actor(true);
                        if(!owner.equals(current.getId()) || (!avatar && current.getRole()!=User.UserRole.ADMIN && current.getRole()!=User.UserRole.PARTNER))
                            throw new AccessDeniedException("Không còn quyền tải ảnh");
                        return CatalogContentService.photo(
                                assets.saveAndFlush(new MediaAsset(key,type,bytes.length,illustrative,owner)),"Ảnh mới");
                    });
        } catch (RuntimeException ex) {
            try {
                storage.delete(key);
            } catch (RuntimeException cleanup) {
                ex.addSuppressed(cleanup);
            }
            throw ex;
        }
    }
}
