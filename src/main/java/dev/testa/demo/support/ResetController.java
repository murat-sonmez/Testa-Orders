package dev.testa.demo.support;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Çalışan bir demo sunucusuna karşı dışarıdan test koşturulacaksa veriyi sıfırlamak için.
 * Varsayılan olarak kapalıdır: demo.reset-endpoint.enabled=true ile açılır.
 */
@RestController
@ConditionalOnProperty(name = "demo.reset-endpoint.enabled", havingValue = "true")
class ResetController {

    private final DemoDataReset reset;

    ResetController(DemoDataReset reset) {
        this.reset = reset;
    }

    @PostMapping("/api/v1/test-support/reset")
    ResponseEntity<Void> reset() {
        reset.reset();
        return ResponseEntity.noContent().build();
    }
}
