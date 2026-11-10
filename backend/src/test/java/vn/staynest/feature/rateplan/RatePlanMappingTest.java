package vn.staynest.feature.rateplan;

import java.util.List;
import jakarta.persistence.*;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.data.repository.query.parser.PartTree;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;
import vn.staynest.feature.roomtype.RoomType;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.user.User;
import static org.junit.jupiter.api.Assertions.*;

class RatePlanMappingTest {
    @Test void offlineMetadataHasDecimalAndTwoRestrictingParentFks(){
        var registry=new StandardServiceRegistryBuilder().applySetting("hibernate.boot.allow_jdbc_metadata_access",false)
            .applySetting("hibernate.dialect","org.hibernate.dialect.MySQLDialect").applySetting("hibernate.hbm2ddl.auto","none").build();
        try{
            var metadata=new MetadataSources(registry).addAnnotatedClass(RatePlan.class).addAnnotatedClass(RoomType.class)
                .addAnnotatedClass(Property.class).addAnnotatedClass(Partner.class).addAnnotatedClass(User.class).addAnnotatedClass(vn.staynest.feature.catalog.MediaAsset.class).addAnnotatedClass(vn.staynest.feature.catalog.PropertyImage.class).addAnnotatedClass(vn.staynest.feature.catalog.RoomImage.class).addAnnotatedClass(vn.staynest.feature.catalog.Amenity.class).addAnnotatedClass(vn.staynest.feature.promotion.Promotion.class)
                .addAnnotatedClass(CancellationPolicy.class).buildMetadata();
            var table=metadata.getEntityBinding(RatePlan.class.getName()).getTable();assertEquals("rate_plans",table.getName());
            var columns=table.getColumns().stream().collect(java.util.stream.Collectors.toMap(c->c.getName(),c->c));
            assertEquals("decimal(5,2)",columns.get("price_modifier_percent").getSqlType(metadata));assertEquals("0",columns.get("price_modifier_percent").getDefaultValue());
            for(String field:List.of("room_type_id","cancellation_policy_id","is_refundable","price_modifier_percent","status","created_at")){assertFalse(columns.get(field).isNullable());}
            for(var pair:List.of(List.of("fk_rate_plans_room_type","room_types","room_type_id"),List.of("fk_rate_plans_policy","cancellation_policies","cancellation_policy_id"))){
                var fk=table.getForeignKeys().values().stream().filter(f->f.getName().equals(pair.get(0))).findFirst().orElseThrow();
                assertEquals(pair.get(1),fk.getReferencedTable().getName());assertEquals(pair.get(2),fk.getColumns().getFirst().getName());
                assertNotEquals("CASCADE",String.valueOf(fk.getOnDeleteAction()));
            }
            assertEquals(List.of("room_type_id","status"),table.getIndexes().get("idx_rate_plans_room_status").getColumns().stream().map(c->c.getName()).toList());
        }finally{StandardServiceRegistryBuilder.destroy(registry);}
    }
    @Test void associationsAreLazyNonUniqueAndDoNotCascade()throws Exception{
        for(String field:List.of("roomType","cancellationPolicy")){
            var mapping=RatePlan.class.getDeclaredField(field);var association=mapping.getAnnotation(ManyToOne.class);var join=mapping.getAnnotation(JoinColumn.class);
            assertEquals(FetchType.LAZY,association.fetch());assertFalse(association.optional());assertEquals(0,association.cascade().length);
            assertFalse(join.nullable());assertFalse(join.unique());
        }
        assertFalse(RatePlan.class.getDeclaredField("roomType").getAnnotation(JoinColumn.class).updatable());
    }
    @Test void mineDerivedQueryScopesByRoomId(){
        assertEquals("roomType.id",new PartTree("findAllByRoomType_Id",RatePlan.class).getParts().iterator().next().getProperty().toDotPath());
        for(var method:RatePlanRepository.class.getDeclaredMethods()){
            if(method.getName().contains("AndCancellationPolicy_Status")){
                var paths=new PartTree(method.getName(),RatePlan.class).getParts().stream().map(p->p.getProperty().toDotPath()).toList();
                assertTrue(paths.containsAll(List.of("status","roomType.status","roomType.property.status","roomType.property.partner.status","cancellationPolicy.status")));
                assertEquals(java.util.Set.of("roomType","cancellationPolicy"),java.util.Set.of(method.getAnnotation(org.springframework.data.jpa.repository.EntityGraph.class).attributePaths()));
            }
        }
        try{assertEquals(LockModeType.PESSIMISTIC_WRITE,RatePlanRepository.class.getMethod("findLockedById",Long.class)
            .getAnnotation(org.springframework.data.jpa.repository.Lock.class).value());}catch(NoSuchMethodException ex){fail(ex);}
    }
}
