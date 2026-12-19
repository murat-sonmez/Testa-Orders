package dev.testa.demo.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

public record CreateOrderRequest(
        @NotEmpty(message = "en az bir sipariş kalemi gerekli") List<@Valid @NotNull Item> items) {

    public record Item(
            @NotNull(message = "productId zorunlu") Long productId,
            @NotNull(message = "quantity zorunlu") @Positive(message = "quantity sıfırdan büyük olmalı") Integer quantity) {
    }
}
