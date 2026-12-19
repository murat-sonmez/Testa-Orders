package dev.testa.demo.order;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Tag("unit")
class OrderStatusTest {

    @ParameterizedTest(name = "{0} -> {1} = {2}")
    @CsvSource({
            "PENDING,PAID,true", "PENDING,CANCELLED,true", "PENDING,SHIPPED,false", "PENDING,PENDING,false",
            "PAID,SHIPPED,true", "PAID,CANCELLED,true", "PAID,PENDING,false", "PAID,PAID,false",
            "SHIPPED,PENDING,false", "SHIPPED,PAID,false", "SHIPPED,CANCELLED,false", "SHIPPED,SHIPPED,false",
            "CANCELLED,PENDING,false", "CANCELLED,PAID,false", "CANCELLED,SHIPPED,false", "CANCELLED,CANCELLED,false"
    })
    void transitionMatrix(OrderStatus from, OrderStatus to, boolean allowed) {
        assertThat(from.canTransitionTo(to)).isEqualTo(allowed);
    }
}
