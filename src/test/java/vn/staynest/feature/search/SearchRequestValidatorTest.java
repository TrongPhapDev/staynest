package vn.staynest.feature.search;

import java.math.BigDecimal;
import java.time.*;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.*;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.search.dto.PropertySearchRequest;
import static org.junit.jupiter.api.Assertions.*;

class SearchRequestValidatorTest {
    static ValidatorFactory factory;
    SearchRequestValidator validator;
    final LocalDate today=LocalDate.of(2026,10,29);
    @BeforeAll static void openValidation() { factory=Validation.buildDefaultValidatorFactory(); }
    @AfterAll static void closeValidation() { factory.close(); }
    @BeforeEach void setup() {
                                                                 
        validator=new SearchRequestValidator(factory.getValidator(),Clock.fixed(Instant.parse("2026-10-28T17:30:00Z"),ZoneOffset.UTC));
    }
    PropertySearchRequest dates(LocalDate in,LocalDate out) {
        return new PropertySearchRequest(" Hanoi ",in,out,4,null,2,null,null,null,null,null,null,null);
    }
    PropertySearchRequest input(Integer adults,Integer children,Integer rooms,Integer page,Integer size,
            Integer stars,BigDecimal min,BigDecimal max,String sort) {
        return new PropertySearchRequest("Hanoi",today,today.plusDays(3),adults,children,rooms,null,stars,min,max,page,size,sort);
    }
    void invalid(PropertySearchRequest request) { assertThrows(InvalidRequestException.class,()->validator.validate(request)); }
    @Test void normalizesCityDefaultsAndComputesCheckoutExclusiveNights() {
        var result=validator.validate(dates(today,today.plusDays(3)));
        assertEquals("Hanoi",result.city()); assertEquals(3,result.nights()); assertEquals(2,result.rooms());
        assertEquals(0,result.children()); assertEquals(0,result.page()); assertEquals(10,result.size());
        assertEquals(SearchCriteria.Sort.TOTAL_PRICE_ASC,result.sort());
    }
    @Test void vietnamTodayIsAllowedEvenWhenUtcIsYesterday() { assertEquals(today,validator.validate(dates(today,today.plusDays(1))).checkIn()); }
    @Test void yesterdayIsRejected() { invalid(dates(today.minusDays(1),today)); }
    @Test void checkInHorizonIncludes365ButNot366Days() {
        assertEquals(30,validator.validate(dates(today.plusDays(365),today.plusDays(395))).nights());
        invalid(dates(today.plusDays(366),today.plusDays(367)));
    }
    @Test void nightBoundariesOneAndThirtyAreAllowed() {
        assertEquals(1,validator.validate(dates(today,today.plusDays(1))).nights());
        assertEquals(30,validator.validate(dates(today,today.plusDays(30))).nights());
    }
    @Test void zeroReversedOrThirtyOneNightsRejected() {
        invalid(dates(today,today)); invalid(dates(today,today.minusDays(1))); invalid(dates(today,today.plusDays(31)));
    }
    @Test void missingDatesOrRequestRejected() { invalid(null); invalid(dates(null,today)); invalid(dates(today,null)); }
    @Test void cityRequiredAndLengthBounded() {
        for(String city:new String[]{null,"  ","a".repeat(101)}) {
            invalid(new PropertySearchRequest(city,today,today.plusDays(1),1,0,1,null,null,null,null,0,10,null));
        }
    }
    @Test void adultsRequiredPositiveAndChildrenNonnegative() {
        for(Integer adults:new Integer[]{null,0,-1}) { invalid(input(adults,0,1,0,10,null,null,null,null)); }
        invalid(input(1,-1,1,0,10,null,null,null,null));
    }
    @Test void quantityRequiredBetweenOneAndTen() {
        for(Integer rooms:new Integer[]{null,0,11}) { invalid(input(1,0,rooms,0,10,null,null,null,null)); }
        assertEquals(10,validator.validate(input(1,0,10,0,10,null,null,null,null)).rooms());
    }
    @Test void paginationBoundsRejectRatherThanClamp() {
        invalid(input(1,0,1,-1,10,null,null,null,null)); invalid(input(1,0,1,0,0,null,null,null,null));
        invalid(input(1,0,1,0,51,null,null,null,null));
        assertEquals(50,validator.validate(input(1,0,1,Integer.MAX_VALUE,50,null,null,null,null)).size());
    }
    @Test void starRatingBoundsOneToFive() {
        invalid(input(1,0,1,0,10,0,null,null,null)); invalid(input(1,0,1,0,10,6,null,null,null));
        assertEquals(5,validator.validate(input(1,0,1,0,10,5,null,null,null)).starRating());
    }
    @Test void moneyFiltersMustBeNonnegativeWholeVndAndOrdered() {
        invalid(input(1,0,1,0,10,null,new BigDecimal("-1"),null,null));
        invalid(input(1,0,1,0,10,null,null,new BigDecimal("1.5"),null));
        invalid(input(1,0,1,0,10,null,BigDecimal.TEN,BigDecimal.ONE,null));
        invalid(input(1,0,1,0,10,null,null,new BigDecimal("1000000000000000000"),null));
        assertEquals(BigDecimal.ZERO,validator.validate(input(1,0,1,0,10,null,BigDecimal.ZERO,BigDecimal.ZERO,null)).minTotalPrice());
    }
    @Test void allowlistedSortDoesNotAcceptArbitraryPropertyOrDirection() {
        assertEquals(SearchCriteria.Sort.REVIEW_RATING_DESC,validator.validate(input(1,0,1,0,10,null,null,null,"reviewRating,desc")).sort());
        for(String sort:new String[]{"","totalPrice,desc","name,asc","totalPrice,asc,id,desc"}) {
            invalid(input(1,0,1,0,10,null,null,null,sort));
        }
    }
}
