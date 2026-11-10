package vn.staynest.feature.search;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.validation.Validation;

import org.junit.jupiter.api.*;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.search.dto.*;

import java.time.*;
import java.util.List;

class PropertySearchServiceTest {
    CriteriaPropertySearchRepository repository = mock(CriteriaPropertySearchRepository.class);
    jakarta.validation.ValidatorFactory factory;
    PropertySearchService service;

    @BeforeEach
    void setup() {
        factory = Validation.buildDefaultValidatorFactory();
        service =
                new PropertySearchService(
                        new SearchRequestValidator(
                                factory.getValidator(),
                                Clock.fixed(Instant.parse("2026-10-29T00:00:00Z"), ZoneOffset.UTC)),
                        repository);
    }

    @AfterEach
    void close() {
        factory.close();
    }

    PropertySearchRequest request(String city, Integer page, Integer size, String sort) {
        return new PropertySearchRequest(
                city,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 4),
                4,
                null,
                2,
                null,
                null,
                null,
                null,
                page,
                size,
                sort);
    }

    @Test
    void passesNormalizedCriteriaToRepositoryAndReturnsTypedPage() {
        ResultPageDTO<PropertySearchResponse> result = ResultPageDTO.of(List.of(), 0, 10, 0);
        when(repository.search(any())).thenReturn(result);
        assertSame(result, service.search(request(" Hanoi ", null, null, null)));
        verify(repository)
                .search(
                        new SearchCriteria(
                                "Hanoi",
                                LocalDate.of(2026, 11, 1),
                                LocalDate.of(2026, 11, 4),
                                4,
                                0,
                                2,
                                3,
                                null,
                                null,
                                null,
                                null,
                                0,
                                10,
                                SearchCriteria.Sort.TOTAL_PRICE_ASC));
    }

    @Test
    void invalidRequestNeverQueriesDatabase() {
        assertThrows(
                InvalidRequestException.class, () -> service.search(request(" ", 0, 10, null)));
        verifyNoInteractions(repository);
    }

    @Test
    void reviewSortIsPassedToRepository() {
        when(repository.search(any())).thenReturn(ResultPageDTO.of(List.of(), 0, 10, 0));
        service.search(request("Hanoi", 0, 10, "reviewRating,desc"));
        verify(repository).search(argThat(c -> c.sort() == SearchCriteria.Sort.REVIEW_RATING_DESC));
    }

    @Test
    void offsetOverflowIsRejectedBeforeRepository() {
        assertThrows(
                InvalidRequestException.class,
                () -> service.search(request("Hanoi", Integer.MAX_VALUE, 50, null)));
        verifyNoInteractions(repository);
    }
}
