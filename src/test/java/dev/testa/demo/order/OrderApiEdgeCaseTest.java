package dev.testa.demo.order;

import static dev.testa.demo.product.ProductCatalogSeeder.KEYBOARD_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.testa.demo.support.ApiTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Testa kataloğunda (henüz) anahtarı olmayan ek API davranışları. Tam test paketinde çalışır;
 * DEMO-... etiketi taşımadığı için Testa'dan anahtarla seçilemez.
 */
class OrderApiEdgeCaseTest extends ApiTestBase {

    @Test
    @DisplayName("Bilinmeyen sipariş 404 döner")
    void unknownOrderReturns404() throws Exception {
        getOrder(424242).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
    }

    @Test
    @DisplayName("Bilinmeyen ürünle sipariş 404 döner ve stok değişmez")
    void unknownProductInOrderIsRejected() throws Exception {
        postOrder("""
                {"items":[{"productId":%d,"quantity":1},{"productId":999,"quantity":1}]}""".formatted(KEYBOARD_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"));
        assertThat(stockOf(KEYBOARD_ID)).isEqualTo(10);
    }

    @Test
    @DisplayName("Boş kalem listesi ve bozuk JSON 400 döner")
    void emptyOrMalformedBodyIsRejected() throws Exception {
        postOrder("{\"items\":[]}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        postOrder("{bozuk").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    @DisplayName("Aynı ürün iki kez gönderilirse 400 döner")
    void duplicateProductIsRejected() throws Exception {
        postOrder("""
                {"items":[{"productId":1,"quantity":1},{"productId":1,"quantity":2}]}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DUPLICATE_PRODUCT"));
    }

    @Test
    @DisplayName("Gönderilmiş sipariş iptal edilemez, iki kez ödenemez")
    void terminalAndRepeatedTransitionsAreRejected() throws Exception {
        long id = createOrder(KEYBOARD_ID, 1);
        action(id, "pay").andExpect(status().isOk());
        action(id, "pay").andExpect(status().isConflict());
        action(id, "ship").andExpect(status().isOk());
        action(id, "cancel").andExpect(status().isConflict());
        getOrder(id).andExpect(jsonPath("$.status").value("SHIPPED"));
        assertThat(stockOf(KEYBOARD_ID)).isEqualTo(9);
    }

    @Test
    @DisplayName("Ödenmiş sipariş iptal edilince stok geri yüklenir")
    void paidOrderCancelRestoresStock() throws Exception {
        long id = createOrder(KEYBOARD_ID, 3);
        action(id, "pay").andExpect(status().isOk());
        action(id, "cancel").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(stockOf(KEYBOARD_ID)).isEqualTo(10);
        action(id, "cancel").andExpect(status().isConflict());
        assertThat(stockOf(KEYBOARD_ID)).isEqualTo(10);
    }
}
