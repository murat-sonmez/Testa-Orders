package dev.testa.demo.product;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;

public record ProductResponse(
        Long id,
        String name,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal price,
        int stock) {

    static ProductResponse from(Product product) {
        return new ProductResponse(product.getId(), product.getName(), product.getPrice(), product.getStock());
    }
}
