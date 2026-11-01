package vn.staynest.feature.rateplan;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RatePriceCalculatorTest {
    BigDecimal price(String value,String modifier){return RatePriceCalculator.calculateNightly(new BigDecimal(value),new BigDecimal(modifier));}
    @Test void appliesNegativeZeroAndPositiveModifiers(){
        assertEquals(new BigDecimal("450000"),price("500000","-10"));
        assertEquals(new BigDecimal("500000"),price("500000","0"));
        assertEquals(new BigDecimal("562500"),price("500000","12.50"));
    }
    @Test void zeroPriceAndModifierBoundariesStayNonnegative(){
        assertEquals(BigDecimal.ZERO,price("500000","-100"));assertEquals(BigDecimal.ZERO,price("0","100"));
        assertEquals(new BigDecimal("1000000"),price("500000","100"));
    }
    @Test void halfUpRoundsOneNightBeforeQuantity(){
        assertEquals(new BigDecimal("101"),price("100","0.50"));
        assertEquals(new BigDecimal("100"),price("100","0.49"));
        assertEquals(new BigDecimal("202"),price("100","0.50").multiply(new BigDecimal("2")));
    }
    @Test void largeValuesDoNotOverflowOrLoseDecimalPrecision(){
        assertEquals(new BigDecimal("1999999999999998"),price("999999999999999","100"));
        assertEquals(new BigDecimal("9007199254740993"),price("9007199254740993","0"));
    }
    @Test void invalidInternalInputsAreRejectedInsteadOfSilentlyRounded(){
        assertThrows(IllegalArgumentException.class,()->RatePriceCalculator.calculateNightly(null,BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,()->RatePriceCalculator.calculateNightly(BigDecimal.ONE,null));
        for(String[] pair:new String[][]{{"-1","0"},{"1.5","0"},{"1","-100.01"},{"1","100.01"},{"1","1.001"}}){
            assertThrows(IllegalArgumentException.class,()->price(pair[0],pair[1]));
        }
    }
}
