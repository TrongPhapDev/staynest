package vn.staynest.feature.property;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import tools.jackson.databind.json.JsonMapper;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.property.dto.PropertyPublicResponse;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PropertyCatalogServiceTest {
    @Mock PropertyRepository properties;
    @Mock jakarta.persistence.EntityManager em;
    PropertyCatalogService service;

    @BeforeEach void setup() { service = new PropertyCatalogService(properties, em); }
    @AfterEach void publicReadsNeverWriteOrLock() {
        verify(properties, never()).save(any());
        verify(properties, never()).saveAndFlush(any());
        verify(properties, never()).flush();
        verify(properties, never()).delete(any());
        verify(properties, never()).findLockedById(any());
    }

    PageRequest page(int number, int size) {
        return PageRequest.of(number, size, Sort.by(Sort.Direction.DESC, "id"));
    }

    Property activeProperty() {
        Partner owner = new Partner(); owner.setId(7L); owner.setStatus(Partner.PartnerStatus.ACTIVE);
        Property p = new Property(); p.setId(19L); p.setPartner(owner); p.setName("StayNest Da Lat");
        p.setStatus(Property.PropertyStatus.ACTIVE); p.setPropertyType(Property.PropertyType.HOMESTAY);
        p.setStarRating((byte) 3); p.setCity("Da Lat"); p.setAddress("12 Example");
        p.setLatitude(new BigDecimal("11.9404192")); p.setLongitude(new BigDecimal("108.4583132"));
        p.setDescription("Public description"); p.setModerationNote("Internal admin note");
        return p;
    }

    @Test void listAlwaysQueriesBothActiveStatusesBeforePagination() {
                                                                                                   
        when(properties.findAllByStatusAndPartner_Status(Property.PropertyStatus.ACTIVE,
                Partner.PartnerStatus.ACTIVE, page(0, 10)))
                .thenReturn(new PageImpl<>(List.of(activeProperty()), page(0, 10), 21));

                                                 
        var result = service.list(0, 10);

                                                                                
        assertEquals(21, result.meta().totalElements());
        assertEquals(3, result.meta().totalPages());
        assertEquals(19L, result.content().getFirst().id());
        verify(properties, never()).findAll(any(PageRequest.class));
        verify(properties, never()).findAllByStatus(any(), any());
    }

    @Test void detailUsesSameVisibilityPredicateAsList() {
        when(properties.findByIdAndStatusAndPartner_Status(19L, Property.PropertyStatus.ACTIVE,
                Partner.PartnerStatus.ACTIVE)).thenReturn(Optional.of(activeProperty()));
        assertEquals(19L, service.getById(19L).id());
        verify(properties, never()).findById(any());
    }

    @Test void hiddenAndMissingDetailUseSame404WithoutUnscopedFallback() {
                                                                                               
        when(properties.findByIdAndStatusAndPartner_Status(19L, Property.PropertyStatus.ACTIVE,
                Partner.PartnerStatus.ACTIVE)).thenReturn(Optional.empty());

        var error = assertThrows(ResourceNotFoundException.class, () -> service.getById(19L));

        assertEquals("Không tìm thấy chỗ nghỉ", error.getMessage());
        verify(properties, never()).findById(any());
    }

    @Test void aLaterReadDoesNotUseAnApplicationCacheOfPreviouslyVisibleProperty() {
        Property p = activeProperty();
        when(properties.findByIdAndStatusAndPartner_Status(19L, Property.PropertyStatus.ACTIVE,
                Partner.PartnerStatus.ACTIVE)).thenAnswer(call ->
                p.getStatus() == Property.PropertyStatus.ACTIVE
                        && p.getPartner().getStatus() == Partner.PartnerStatus.ACTIVE
                        ? Optional.of(p) : Optional.empty());
        assertEquals(19L, service.getById(19L).id());
        p.getPartner().setStatus(Partner.PartnerStatus.SUSPENDED);
        assertThrows(ResourceNotFoundException.class, () -> service.getById(19L));
        verify(properties, times(2)).findByIdAndStatusAndPartner_Status(19L, Property.PropertyStatus.ACTIVE,
                Partner.PartnerStatus.ACTIVE);
                                                                                                     
    }

    @Test void invalidPageAndSizeAre400BeforeQuery() {
        for (int[] input : List.of(new int[] {-1, 10}, new int[] {0, 0}, new int[] {0, 51})) {
            assertThrows(InvalidRequestException.class, () -> service.list(input[0], input[1]));
        }
        verifyNoInteractions(properties);
    }

    @Test void size50BoundaryIsAccepted() {
        when(properties.findAllByStatusAndPartner_Status(Property.PropertyStatus.ACTIVE,
                Partner.PartnerStatus.ACTIVE, page(0, 50))).thenReturn(Page.empty(page(0, 50)));
        assertEquals(50, service.list(0, 50).meta().pageSize());
    }

    @Test void invalidIdIs400BeforeQuery() {
        for (Long id : new Long[] {null, 0L, -1L}) {
            assertThrows(InvalidRequestException.class, () -> service.getById(id));
        }
        verifyNoInteractions(properties);
    }

    @Test void emptyCatalogIsAnEmptyPage() {
        when(properties.findAllByStatusAndPartner_Status(Property.PropertyStatus.ACTIVE,
                Partner.PartnerStatus.ACTIVE, page(0, 10))).thenReturn(Page.empty(page(0, 10)));
        var result = service.list(0, 10);
        assertTrue(result.content().isEmpty());
        assertEquals(0, result.meta().totalElements());
    }

    @Test void pageBeyondDataIsEmptyButRetainsScopedTotal() {
        when(properties.findAllByStatusAndPartner_Status(Property.PropertyStatus.ACTIVE,
                Partner.PartnerStatus.ACTIVE, page(999, 10)))
                .thenReturn(new PageImpl<>(List.of(), page(999, 10), 3));
        var result = service.list(999, 10);
        assertTrue(result.content().isEmpty());
        assertEquals(3, result.meta().totalElements());
    }

    @Test void publicDtoContainsOnlyCatalogFieldsAndNeverTraversesPartner() {
        Property p = activeProperty();
        Partner lazyOwner = mock(Partner.class);
        p.setPartner(lazyOwner);
        var result = PropertyPublicResponse.fromEntity(p);
        var json = new JsonMapper().readTree(new JsonMapper().writeValueAsString(result));
        var fields = new java.util.HashSet<String>();
        json.propertyNames().forEach(fields::add);
        assertEquals(java.util.Set.of("id", "name", "propertyType", "starRating", "city", "address",
                "latitude", "longitude", "description", "primaryImageUrl", "primaryImageAi"), fields);
        assertEquals(new BigDecimal("108.4583132"), result.longitude());
        assertEquals("Public description", result.description());
        verifyNoInteractions(lazyOwner);
    }
}
