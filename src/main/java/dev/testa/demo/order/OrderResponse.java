package dev.testa.demo.order;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        OrderStatus status,
        List<Item> items,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal totalAmount,
        Instant createdAt,
        Instant updatedAt) {

    public record Item(
            Long productId,
            String productName,
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal unitPrice,
            int quantity,
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal lineTotal) {
    }

    static OrderResponse from(Order order) {
        List<Item> items = order.getItems().stream()
                .map(i -> new Item(i.getProductId(), i.getProductName(), i.getUnitPrice(), i.getQuantity(),
                        i.getLineTotal()))
                .toList();
        return new OrderResponse(order.getId(), order.getStatus(), items, order.getTotalAmount(),
                order.getCreatedAt(), order.getUpdatedAt());
    }
}
