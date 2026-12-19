package dev.testa.demo.order;

import static dev.testa.demo.product.ProductCatalogSeeder.KEYBOARD_ID;
import static dev.testa.demo.product.ProductCatalogSeeder.MONITOR_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.testa.demo.support.ApiTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** FR-03 — Sipariş durum geçişleri ve iptal. */
@Tag("FR-03")
class OrderLifecycleApiTest extends ApiTestBase {

    @Test
    @Tag("DEMO-LIFE-001")
    @DisplayName("DEMO-LIFE-001: Bekleyen sipariş başarıyla ödenir ve durumu PAID olur")
    void pendingOrderCanBePaid() throws Exception {
        long id = createOrder(KEYBOARD_ID, 1);

        action(id, "pay")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
        getOrder(id).andExpect(jsonPath("$.status").value("PAID"));
    }

    @Test
    @Tag("DEMO-LIFE-002")
    @DisplayName("DEMO-LIFE-002: Ödenmiş sipariş gönderilebilir ve durumu SHIPPED olur")
    void paidOrderCanBeShipped() throws Exception {
        long id = createOrder(KEYBOARD_ID, 1);
        action(id, "pay").andExpect(status().isOk());

        action(id, "ship")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHIPPED"));
        getOrder(id).andExpect(jsonPath("$.status").value("SHIPPED"));
    }

    @Test
    @Tag("DEMO-LIFE-003")
    @DisplayName("DEMO-LIFE-003: Ödenmemiş sipariş gönderilmek istenirse işlem reddedilir ve durumu değişmez")
    void unpaidOrderCannotBeShipped() throws Exception {
        long id = createOrder(KEYBOARD_ID, 1);

        action(id, "ship")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
        getOrder(id).andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    @Tag("DEMO-LIFE-004")
    @DisplayName("DEMO-LIFE-004: Bekleyen sipariş iptal edilir; durum CANCELLED olur ve stok geri yüklenir")
    void pendingOrderCancelRestoresStock() throws Exception {
        int before = stockOf(MONITOR_ID);
        long id = createOrder(MONITOR_ID, 2);
        assertThat(stockOf(MONITOR_ID)).isEqualTo(before - 2);

        action(id, "cancel")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        getOrder(id).andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(stockOf(MONITOR_ID)).isEqualTo(before);
    }
}
