package dev.testa.demo.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.testa.demo.common.Money;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
class ProductTest {

    @Test
    void decreaseAndIncreaseStock() {
        Product product = new Product(1L, "A", Money.of("10.00"), 5);
        product.decreaseStock(5);
        assertThat(product.getStock()).isZero();
        product.increaseStock(2);
        assertThat(product.getStock()).isEqualTo(2);
    }

    @Test
    void cannotDecreaseBelowZero() {
        Product product = new Product(1L, "A", Money.of("10.00"), 1);
        assertThatThrownBy(() -> product.decreaseStock(2)).isInstanceOf(IllegalStateException.class);
        assertThat(product.getStock()).isEqualTo(1);
    }
}
