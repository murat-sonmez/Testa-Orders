package dev.testa.demo.support;

import dev.testa.demo.order.OrderRepository;
import dev.testa.demo.product.ProductCatalogSeeder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Siparişleri siler ve kataloğu başlangıç durumuna döndürür. */
@Component
public class DemoDataReset {

    private final OrderRepository orders;
    private final ProductCatalogSeeder seeder;

    public DemoDataReset(OrderRepository orders, ProductCatalogSeeder seeder) {
        this.orders = orders;
        this.seeder = seeder;
    }

    @Transactional
    public void reset() {
        orders.deleteAll();
        orders.flush();
        seeder.resetToDefaults();
    }
}
