package dev.testa.demo.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import dev.testa.demo.product.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * API/entegrasyon testleri için ortak temel. Uygulama bağlamı test ortamında açılır,
 * her testten önce veri sıfırlanır; testler birbirinden ve çalıştırma sırasından bağımsızdır.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Tag("api")
public abstract class ApiTestBase {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ProductRepository products;

    @Autowired
    private DemoDataReset dataReset;

    @BeforeEach
    void resetData() {
        dataReset.reset();
    }

    protected ResultActions postOrder(String json) throws Exception {
        return mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    protected long createOrder(long productId, int quantity) throws Exception {
        String body = postOrder(orderJson(productId, quantity))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    protected ResultActions action(long orderId, String action) throws Exception {
        return mvc.perform(post("/api/v1/orders/{id}/" + action, orderId));
    }

    protected ResultActions getOrder(long orderId) throws Exception {
        return mvc.perform(get("/api/v1/orders/{id}", orderId));
    }

    protected int stockOf(long productId) {
        return products.findById(productId).orElseThrow().getStock();
    }

    protected static String orderJson(long productId, int quantity) {
        return """
                {"items":[{"productId":%d,"quantity":%d}]}""".formatted(productId, quantity);
    }
}
