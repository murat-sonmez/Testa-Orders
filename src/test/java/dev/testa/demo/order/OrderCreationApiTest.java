package dev.testa.demo.order;

import static dev.testa.demo.product.ProductCatalogSeeder.KEYBOARD_ID;
import static dev.testa.demo.product.ProductCatalogSeeder.MONITOR_ID;
import static dev.testa.demo.product.ProductCatalogSeeder.MOUSE_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.testa.demo.support.ApiTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** FR-02 — Sipariş oluşturma ve stok kontrolü. */
@Tag("FR-02")
class OrderCreationApiTest extends ApiTestBase {

    @Autowired
    private OrderRepository orders;

    @Test
    @Tag("DEMO-ORD-001")
    @DisplayName("DEMO-ORD-001: Geçerli ürün ve miktarla sipariş oluşturulur; toplam tutar doğru hesaplanır")
    void createsOrderWithCorrectTotal() throws Exception {
        // 2 x 749.90 + 3 x 249.50 = 1499.80 + 748.50 = 2248.30
        postOrder("""
                {"items":[
                  {"productId":%d,"quantity":2},
                  {"productId":%d,"quantity":3}
                ]}""".formatted(KEYBOARD_ID, MOUSE_ID))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/api/v1/orders/")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].productId").value(KEYBOARD_ID))
                .andExpect(jsonPath("$.items[0].unitPrice").value("749.90"))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].lineTotal").value("1499.80"))
                .andExpect(jsonPath("$.items[1].lineTotal").value("748.50"))
                .andExpect(jsonPath("$.totalAmount").value("2248.30"));
    }

    @Test
    @Tag("DEMO-ORD-002")
    @DisplayName("DEMO-ORD-002: Miktar sıfır veya negatifse istek reddedilir")
    void rejectsZeroOrNegativeQuantity() throws Exception {
        for (int quantity : new int[] {0, -1}) {
            postOrder(orderJson(KEYBOARD_ID, quantity))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        assertThat(orders.count()).isZero();
        assertThat(stockOf(KEYBOARD_ID)).isEqualTo(10);
    }

    @Test
    @Tag("DEMO-ORD-003")
    @DisplayName("DEMO-ORD-003: Stok yetersizse istek reddedilir ve sipariş oluşturulmaz")
    void rejectsWhenStockIsInsufficient() throws Exception {
        // İlk kalem geçerli, ikinci kalemin stoğu yetersiz: hiçbir stok değişmemeli.
        postOrder("""
                {"items":[
                  {"productId":%d,"quantity":1},
                  {"productId":%d,"quantity":6}
                ]}""".formatted(KEYBOARD_ID, MONITOR_ID))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"));

        assertThat(orders.count()).isZero();
        assertThat(stockOf(KEYBOARD_ID)).isEqualTo(10);
        assertThat(stockOf(MONITOR_ID)).isEqualTo(5);
    }

    @Test
    @Tag("DEMO-ORD-004")
    @DisplayName("DEMO-ORD-004: Sipariş oluşturulduktan sonra ürün stoğu sipariş miktarı kadar azalır")
    void decreasesStockByOrderedQuantity() throws Exception {
        int before = stockOf(MOUSE_ID);

        createOrder(MOUSE_ID, 4);

        assertThat(stockOf(MOUSE_ID)).isEqualTo(before - 4);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/products/{id}", MOUSE_ID))
                .andExpect(jsonPath("$.stock").value(before - 4));
    }
}
