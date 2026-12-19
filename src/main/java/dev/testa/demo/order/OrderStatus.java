package dev.testa.demo.order;

import java.util.EnumSet;
import java.util.Set;

/**
 * Sipariş durumları ve izin verilen geçişler.
 *
 * <pre>
 * PENDING ──pay──► PAID ──ship──► SHIPPED
 *    │               │
 *    └──cancel──┬────┘
 *               ▼
 *           CANCELLED
 * </pre>
 */
public enum OrderStatus {
    PENDING,
    PAID,
    SHIPPED,
    CANCELLED;

    public Set<OrderStatus> allowedNext() {
        return switch (this) {
            case PENDING -> EnumSet.of(PAID, CANCELLED);
            case PAID -> EnumSet.of(SHIPPED, CANCELLED);
            case SHIPPED, CANCELLED -> EnumSet.noneOf(OrderStatus.class);
        };
    }

    public boolean canTransitionTo(OrderStatus target) {
        return allowedNext().contains(target);
    }
}
