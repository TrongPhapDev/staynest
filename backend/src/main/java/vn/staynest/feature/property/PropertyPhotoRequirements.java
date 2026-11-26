package vn.staynest.feature.property;

import jakarta.persistence.EntityManager;
import vn.staynest.exception.ResourceConflictException;

final class PropertyPhotoRequirements {
    private PropertyPhotoRequirements() {}

    static void requireComplete(EntityManager entityManager, Long propertyId) {
        Number propertyPhotos = (Number) entityManager.createNativeQuery(
                "select count(*) from property_images where property_id = :propertyId")
                .setParameter("propertyId", propertyId)
                .getSingleResult();
        if (propertyPhotos.longValue() < 5) {
            throw new ResourceConflictException("Cần ít nhất 5 ảnh riêng của chỗ nghỉ trước khi gửi duyệt");
        }

        Number activeRooms = (Number) entityManager.createNativeQuery(
                "select count(*) from room_types where property_id = :propertyId and status = 'ACTIVE'")
                .setParameter("propertyId", propertyId)
                .getSingleResult();
        if (activeRooms.longValue() == 0) {
            throw new ResourceConflictException("Cần ít nhất một loại phòng đang mở trước khi gửi duyệt");
        }

        Number incompleteRooms = (Number) entityManager.createNativeQuery(
                "select count(*) from room_types r where r.property_id = :propertyId "
                        + "and r.status = 'ACTIVE' and (select count(*) from room_images i "
                        + "where i.room_type_id = r.id) < 2")
                .setParameter("propertyId", propertyId)
                .getSingleResult();
        if (incompleteRooms.longValue() > 0) {
            throw new ResourceConflictException("Mỗi loại phòng đang mở cần ít nhất 2 ảnh riêng");
        }
    }
}
