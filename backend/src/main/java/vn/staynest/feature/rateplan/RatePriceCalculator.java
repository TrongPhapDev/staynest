package vn.staynest.feature.rateplan;

import java.math.BigDecimal;
import java.math.RoundingMode;

   
                                                                       
            
   
public final class RatePriceCalculator {
    private RatePriceCalculator() {
    }

    public static BigDecimal calculateNightly(BigDecimal price, BigDecimal modifierPercent) {
        if (price == null || price.signum() < 0 || price.stripTrailingZeros().scale() > 0
                || modifierPercent == null || modifierPercent.compareTo(new BigDecimal("-100")) < 0
                || modifierPercent.compareTo(new BigDecimal("100")) > 0
                || modifierPercent.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Invalid nightly price or rate modifier");
        }
        return price.multiply(new BigDecimal("100").add(modifierPercent)).movePointLeft(2)
                .setScale(0, RoundingMode.HALF_UP);
    }
}
