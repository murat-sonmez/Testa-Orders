package dev.testa.demo.product;

import dev.testa.demo.common.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository products;

    public ProductService(ProductRepository products) {
        this.products = products;
    }

    public List<ProductResponse> list() {
        return products.findAllByOrderByIdAsc().stream().map(ProductResponse::from).toList();
    }

    public ProductResponse get(Long id) {
        return products.findById(id)
                .map(ProductResponse::from)
                .orElseThrow(() -> new NotFoundException("PRODUCT_NOT_FOUND", "Ürün bulunamadı: " + id));
    }
}
