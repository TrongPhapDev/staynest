package vn.staynest.feature.search;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import vn.staynest.feature.availability.RoomAvailability;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.rateplan.RatePlan;
import vn.staynest.feature.roomtype.RoomType;
import static org.junit.jupiter.api.Assertions.*;

class SearchStayCalculatorTest {
    final SearchStayCalculator calculator=new SearchStayCalculator();
    final LocalDate day=LocalDate.of(2026,11,1);
    Partner partner; Property property; RoomType room; RatePlan rate; CancellationPolicy policy;
    @BeforeEach void fixture() {
        partner=new Partner(); partner.setStatus(Partner.PartnerStatus.ACTIVE);
        property=new Property(); property.setId(10L); property.setPartner(partner); property.setStatus(Property.PropertyStatus.ACTIVE);
        room=new RoomType(); room.setId(20L); room.setProperty(property); room.setMaxAdults(2); room.setMaxChildren(1);
        room.setBasePrice(new BigDecimal("500000")); room.setStatus(RoomType.RoomStatus.ACTIVE);
        policy=new CancellationPolicy(); policy.setStatus(CancellationPolicy.PolicyStatus.ACTIVE);
        rate=new RatePlan(); rate.setId(30L); rate.setRoomType(room); rate.setCancellationPolicy(policy);
        rate.setStatus(RatePlan.RateStatus.ACTIVE); rate.setPriceModifierPercent(new BigDecimal("-10"));
    }
    SearchCriteria criteria(int adults,int children,int rooms,int nights) {
        return new SearchCriteria("Hanoi",day,day.plusDays(nights),adults,children,rooms,nights,
                null,null,null,null,0,10,SearchCriteria.Sort.TOTAL_PRICE_ASC);
    }
    RoomAvailability stock(int offset,int available,String override) {
        var row=new RoomAvailability(); row.setRoomType(room); row.setStayDate(day.plusDays(offset));
        row.reviseCapacity(available,override==null ? null : new BigDecimal(override)); return row;
    }
    SearchStayCalculator.StayQuote quote(List<RoomAvailability> calendar) { return calculator.evaluate(criteria(4,2,2,3),room,rate,calendar).orElseThrow(); }
    List<RoomAvailability> full() { return List.of(stock(0,5,null),stock(1,4,null),stock(2,3,null)); }
    @Test void pricesAllNightsAndQuantityWithDateOverrideAndModifier() {
        var result=quote(List.of(stock(0,5,null),stock(1,4,"600000"),stock(2,3,"400000")));
        assertEquals(new BigDecimal("2700000"),result.totalPrice()); assertEquals(3,result.minRoomsAvailable());
        assertEquals(2,result.quantity()); assertEquals(3,result.nights()); assertEquals("VND",result.currency());
        assertEquals(10L,result.propertyId()); assertEquals(20L,result.roomTypeId()); assertEquals(30L,result.ratePlanId());
    }
    @Test void aMissingNightCannotBeReplacedByCheckoutRow() {
        assertTrue(calculator.evaluate(criteria(1,0,1,3),room,rate,List.of(stock(0,5,null),stock(2,5,null),stock(3,5,null))).isEmpty());
    }
    @Test void insufficientStockForAnyNightExcludesWholeStay() {
        assertTrue(calculator.evaluate(criteria(4,0,2,3),room,rate,List.of(stock(0,5,null),stock(1,1,null),stock(2,5,null))).isEmpty());
    }
    @Test void emptyCalendarAndSoldOutDayAreNotBookable() {
        assertTrue(calculator.evaluate(criteria(1,0,1,1),room,rate,List.of()).isEmpty());
        assertTrue(calculator.evaluate(criteria(1,0,1,1),room,rate,List.of(stock(0,0,null))).isEmpty());
    }
    @Test void checkoutAndEarlierDaysDoNotAffectPriceOrMinimum() {
        var calendar=new ArrayList<>(full()); calendar.add(stock(3,0,"999999")); calendar.add(stock(-1,0,"999999"));
        assertEquals(quote(full()),quote(calendar));
    }
    @Test void calendarOrderDoesNotChangeResult() { assertEquals(quote(full()),quote(List.of(full().get(2),full().get(0),full().get(1)))); }
    @Test void zeroOverrideIsFreeAndNullFallsBackToRoomBase() {
        var result=quote(List.of(stock(0,5,"0"),stock(1,5,null),stock(2,5,"0")));
        assertEquals(new BigDecimal("900000"),result.totalPrice());
    }
    @Test void roundsPerRoomPerNightBeforeMultiplicationAndSummation() {
        room.setBasePrice(new BigDecimal("100")); rate.setPriceModifierPercent(new BigDecimal("0.50"));
        assertEquals(new BigDecimal("606"),quote(full()).totalPrice());                           
    }
    @Test void maximumMoneyDoesNotOverflowIntegerOrLongIntermediate() {
        room.setBasePrice(new BigDecimal("999999999999999")); rate.setPriceModifierPercent(new BigDecimal("100"));
        var calendar=new ArrayList<RoomAvailability>(); for(int i=0;i<30;i++) { calendar.add(stock(i,10,null)); }
        var result=calculator.evaluate(criteria(20,10,10,30),room,rate,calendar).orElseThrow();
        assertEquals(new BigDecimal("599999999999999400"),result.totalPrice());
    }
    @Test void adultsAndChildrenHaveSeparateCapacityLimits() {
        assertTrue(calculator.evaluate(criteria(5,0,2,3),room,rate,full()).isEmpty());
        assertTrue(calculator.evaluate(criteria(1,3,2,3),room,rate,full()).isEmpty());
        assertTrue(calculator.evaluate(criteria(4,2,2,3),room,rate,full()).isPresent());
    }
    @Test void largeCapacityMultiplicationDoesNotOverflowInt() {
        room.setMaxAdults(Integer.MAX_VALUE);
        assertTrue(calculator.evaluate(criteria(Integer.MAX_VALUE,0,2,3),room,rate,full()).isPresent());
    }
    @Test void inactiveRoomIsExcluded() { room.setStatus(RoomType.RoomStatus.INACTIVE); assertTrue(calculator.evaluate(criteria(1,0,1,3),room,rate,full()).isEmpty()); }
    @Test void inactivePropertyIsExcluded() { property.setStatus(Property.PropertyStatus.INACTIVE); assertTrue(calculator.evaluate(criteria(1,0,1,3),room,rate,full()).isEmpty()); }
    @Test void suspendedPartnerIsExcluded() { partner.setStatus(Partner.PartnerStatus.SUSPENDED); assertTrue(calculator.evaluate(criteria(1,0,1,3),room,rate,full()).isEmpty()); }
    @Test void inactiveRateIsExcluded() { rate.setStatus(RatePlan.RateStatus.INACTIVE); assertTrue(calculator.evaluate(criteria(1,0,1,3),room,rate,full()).isEmpty()); }
    @Test void inactivePolicyExcludesEvenNonrefundableRate() {
        rate.setRefundable(false); policy.setStatus(CancellationPolicy.PolicyStatus.INACTIVE);
        assertTrue(calculator.evaluate(criteria(1,0,1,3),room,rate,full()).isEmpty());
    }
    @Test void aRateFromAnotherRoomCannotBeUsed() {
        RoomType other=new RoomType(); other.setId(21L); rate.setRoomType(other);
        assertTrue(calculator.evaluate(criteria(1,0,1,3),room,rate,full()).isEmpty());
    }
    @Test void stockFromAnotherRoomCannotBeCombined() {
        var foreign=stock(1,5,null); RoomType other=new RoomType(); other.setId(21L); foreign.setRoomType(other);
        assertThrows(IllegalArgumentException.class,()->quote(List.of(stock(0,5,null),foreign,stock(2,5,null))));
    }
    @Test void duplicateDatesFailInsteadOfInflatingCoverage() {
        assertThrows(IllegalArgumentException.class,()->quote(List.of(stock(0,5,null),stock(0,5,null),stock(2,5,null))));
    }
    @Test void invalidMoneyOrInventoryDoesNotProduceCheapResult() {
        room.setBasePrice(new BigDecimal("-1")); assertThrows(IllegalArgumentException.class,()->quote(full()));
        room.setBasePrice(BigDecimal.ONE); var broken=stock(0,5,null); ReflectionTestUtils.setField(broken,"roomsAvailable",6);
        assertThrows(IllegalArgumentException.class,()->quote(List.of(broken,stock(1,5,null),stock(2,5,null))));
    }
    @Test void evaluationDoesNotMutateInventoryOrPrice() {
        var calendar=full(); quote(calendar); quote(calendar);
        assertEquals(5,calendar.getFirst().getTotalRooms()); assertEquals(5,calendar.getFirst().getRoomsAvailable());
        assertNull(calendar.getFirst().getVersion()); assertNull(calendar.getFirst().getPriceOverride());
        assertEquals(new BigDecimal("500000"),room.getBasePrice());
    }
    @Test void minMaxFiltersAreNotAppliedToIndividualPairsBeforeChoosingPropertyWinner() {
        var filtered=new SearchCriteria("Hanoi",day,day.plusDays(3),1,0,1,3,null,null,
                new BigDecimal("9999999"),new BigDecimal("99999999"),0,10,SearchCriteria.Sort.TOTAL_PRICE_ASC);
        assertTrue(calculator.evaluate(filtered,room,rate,full()).isPresent());
    }
}
