package dev.testa.demo.support;

import dev.testa.demo.product.ProductCatalogSeeder;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
class StartupSeeder implements ApplicationRunner {

    private final ProductCatalogSeeder seeder;

    StartupSeeder(ProductCatalogSeeder seeder) {
        this.seeder = seeder;
    }

    @Override
    public void run(ApplicationArguments args) {
        seeder.seedIfEmpty();
    }
}
