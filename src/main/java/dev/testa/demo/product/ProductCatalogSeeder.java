package dev.testa.demo.product;

import dev.testa.demo.common.Money;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sabit başlangıç kataloğu. Uygulama açılışında ve testlerde aynı veriyi üretir;
 * böylece testlerin sonucu çalıştırma sırasına bağlı olmaz.
 */
@Component
public class ProductCatalogSeeder {

    public static final long KEYBOARD_ID = 1L;
    public static final long MOUSE_ID = 2L;
    public static final long MONITOR_ID = 3L;

    private final ProductRepository products;

    public ProductCatalogSeeder(ProductRepository products) {
        this.products = products;
    }

    public static List<Product> defaultProducts() {
        return List.of(
                new Product(KEYBOARD_ID, "Mekanik Klavye", Money.of("749.90"), 10),
                new Product(MOUSE_ID, "Kablosuz Mouse", Money.of("249.50"), 25),
                new Product(MONITOR_ID, "27\" Monitör", Money.of("4999.00"), 5));
    }

    /** Ürün tablosunu silip varsayılan ürünleri yeniden yükler. */
    @Transactional
    public void resetToDefaults() {
        products.deleteAllInBatch();
        products.saveAll(defaultProducts());
    }

    @Transactional
    public void seedIfEmpty() {
        if (products.count() == 0) {
            products.saveAll(defaultProducts());
        }
    }
}
