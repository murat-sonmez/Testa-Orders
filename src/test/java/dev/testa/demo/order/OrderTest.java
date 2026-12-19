package dev.testa.demo.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.testa.demo.common.Money;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
class OrderTest {

    @Test
    void totalIsSumOfLineTotalsWithoutFloatingPointError() {
        Order order = new Order();
        order.addItem(1L, "A", Money.of("0.10"), 3);   // 0.30 (double ile 0.30000000000000004)
        order.addItem(2L, "B", Money.of("19.99"), 7);  // 139.93

        assertThat(order.getTotalAmount()).isEqualByComparingTo("140.23");
        assertThat(order.getTotalAmount().scale()).isEqualTo(2);
    }

    @Test
    void newOrderIsPending() {
        assertThat(new Order().getStatus()).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    void payThenShip() {
        Order order = new Order();
        order.pay();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        order.ship();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.SHIPPED);
    }

    @Test
    void shippingUnpaidOrderFailsAndKeepsStatus() {
        Order order = new Order();
        assertThatThrownBy(order::ship)
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("PENDING");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    void shippedOrderCannotBeCancelled() {
        Order order = new Order();
        order.pay();
        order.ship();
        assertThatThrownBy(order::cancel).isInstanceOf(InvalidStatusTransitionException.class);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.SHIPPED);
    }

    @Test
    void nonPositiveQuantityIsRejected() {
        Order order = new Order();
        assertThatThrownBy(() -> order.addItem(1L, "A", Money.of("1.00"), 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(order.getItems()).isEmpty();
    }
}
