package dev.testa.demo.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Para hesapları için ortak yardımcılar. Tutarlar her zaman 2 ondalıklı BigDecimal olarak tutulur. */
public final class Money {

    public static final int SCALE = 2;

    private Money() {
    }

    public static BigDecimal of(String amount) {
        return normalize(new BigDecimal(amount));
    }

    public static BigDecimal normalize(BigDecimal amount) {
        return amount.setScale(SCALE, RoundingMode.HALF_UP);
    }

    public static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(SCALE);
    }
}
