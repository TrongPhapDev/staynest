package vn.staynest.feature.promotion;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.staynest.exception.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@ExtendWith(MockitoExtension.class)
class PromotionTest {
    LocalDate day = LocalDate.of(2026, 11, 4);

    Promotion promo(Promotion.Type type, String value, String cap, Integer limit) {
        var p = Promotion.create("SALE");
        p.revise(
                type,
                new BigDecimal(value),
                cap == null ? null : new BigDecimal(cap),
                day,
                day,
                limit,
                Promotion.Status.ACTIVE);
        return p;
    }

    @Test
    void percentageRoundsHalfUpInWholeVnd() {
        assertEquals(
                new BigDecimal("11"),
                promo(Promotion.Type.PERCENT, "10", null, null)
                        .discount(new BigDecimal("105"), day));
    }

    @Test
    void capAppliesToPercentage() {
        assertEquals(
                new BigDecimal("50"),
                promo(Promotion.Type.PERCENT, "50", "50", null)
                        .discount(new BigDecimal("1000"), day));
    }

    @Test
    void fixedAmountCannotExceedOriginal() {
        assertEquals(
                new BigDecimal("100"),
                promo(Promotion.Type.FIXED_AMOUNT, "500", null, null)
                        .discount(new BigDecimal("100"), day));
    }

    @Test
    void validDatesAreInclusive() {
        var p = promo(Promotion.Type.PERCENT, "100", null, null);
        assertEquals(new BigDecimal("100"), p.discount(new BigDecimal("100"), day));
        assertThrows(
                ResourceConflictException.class,
                () -> p.discount(BigDecimal.ONE, day.minusDays(1)));
        assertThrows(
                ResourceConflictException.class, () -> p.discount(BigDecimal.ONE, day.plusDays(1)));
    }

    @Test
    void finalSlotIsReservedAndReturned() {
        var p = promo(Promotion.Type.PERCENT, "10", null, 1);
        p.reserve();
        assertThrows(ResourceConflictException.class, () -> p.discount(BigDecimal.TEN, day));
        p.release();
        assertEquals(BigDecimal.ONE, p.discount(BigDecimal.TEN, day));
    }

    @Test
    void counterCannotBecomeNegative() {
        assertThrows(
                ResourceConflictException.class,
                () -> promo(Promotion.Type.PERCENT, "10", null, null).release());
    }

    @Test
    void loweringLimitBelowUsedIsRejected() {
        var p = promo(Promotion.Type.PERCENT, "10", null, 2);
        p.reserve();
        p.reserve();
        assertThrows(
                ResourceConflictException.class,
                () ->
                        p.revise(
                                Promotion.Type.PERCENT,
                                BigDecimal.TEN,
                                null,
                                day,
                                day,
                                1,
                                Promotion.Status.ACTIVE));
    }

    @Test
    void inactiveCannotBeQuoted() {
        var p = promo(Promotion.Type.PERCENT, "10", null, null);
        p.revise(
                Promotion.Type.PERCENT,
                BigDecimal.TEN,
                null,
                day,
                day,
                null,
                Promotion.Status.INACTIVE);
        assertThrows(ResourceConflictException.class, () -> p.discount(BigDecimal.TEN, day));
    }
    @Test void minimumAmountIsInclusiveAndCannotBeForgedByQuote(){var p=promo(Promotion.Type.PERCENT,"10",null,null);p.revise(Promotion.Type.PERCENT,BigDecimal.TEN,null,day,day,null,Promotion.Status.ACTIVE,new BigDecimal("1000"));assertThrows(ResourceConflictException.class,()->p.discount(new BigDecimal("999"),day));assertEquals(new BigDecimal("100"),p.discount(new BigDecimal("1000"),day));}
}
