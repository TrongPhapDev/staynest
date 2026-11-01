package vn.staynest.feature.cancellationpolicy;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.*;
import org.springframework.data.domain.*;
import vn.staynest.exception.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class CancellationPolicyCatalogTest {
    CancellationPolicyRepository policies;
    CancellationPolicyCatalogServiceImpl service;
    CancellationPolicy policy;

    @BeforeEach
    void setup() {
        policies = mock(CancellationPolicyRepository.class);
        service = new CancellationPolicyCatalogServiceImpl(policies);
        policy = new CancellationPolicy();
        policy.setId(11L);
        policy.setName("Flexible");
        policy.setFreeCancelBeforeHours(24);
        policy.setPenaltyPercent(new BigDecimal("50.00"));
    }

    @Test
    void activeFilterIsAppliedBeforePagination() {
        var pageable = PageRequest.of(1, 2, Sort.by(Sort.Direction.DESC, "id"));
        when(policies.findAllByStatus(CancellationPolicy.PolicyStatus.ACTIVE, pageable))
                .thenReturn(new PageImpl<>(List.of(policy), pageable, 3));
        var result = service.list(1, 2);
        assertEquals(11L, result.content().getFirst().id());
        assertEquals(3, result.meta().totalElements());
        assertEquals(2, result.meta().totalPages());
        verify(policies, never()).findAll(any(Pageable.class));
        verify(policies, never()).findLockedById(any());
    }

    @Test
    void emptyListIsEmptyPage() {
        var pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        when(policies.findAllByStatus(CancellationPolicy.PolicyStatus.ACTIVE, pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));
        assertTrue(service.list(0, 10).content().isEmpty());
    }

    @Test
    void detailQueriesActiveAndMapsScalarValues() {
        when(policies.findByIdAndStatus(11L, CancellationPolicy.PolicyStatus.ACTIVE)).thenReturn(Optional.of(policy));
        var result = service.getById(11L);
        assertEquals(24, result.freeCancelBeforeHours());
        assertEquals(new BigDecimal("50.00"), result.penaltyPercent());
        verify(policies, never()).findById(any());
    }

    @Test
    void missingOrInactiveDetailIsOpaque404() {
        when(policies.findByIdAndStatus(any(), any())).thenReturn(Optional.empty());
        assertEquals("Không tìm thấy chính sách hủy",
                assertThrows(ResourceNotFoundException.class, () -> service.getById(11L)).getMessage());
    }

    @Test
    void invalidIdsAndPaginationDoNotQuery() {
        assertThrows(InvalidRequestException.class, () -> service.getById(null));
        assertThrows(InvalidRequestException.class, () -> service.getById(0L));
        assertThrows(InvalidRequestException.class, () -> service.list(-1, 10));
        assertThrows(InvalidRequestException.class, () -> service.list(0, 0));
        assertThrows(InvalidRequestException.class, () -> service.list(0, 51));
        verifyNoInteractions(policies);
    }
}
