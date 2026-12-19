package dev.testa.demo.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.testa.demo.common.ApiException;
import dev.testa.demo.common.Money;
import dev.testa.demo.product.Product;
import dev.testa.demo.product.ProductRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Servis iş kuralları; Spring bağlamı ve veritabanı olmadan. */
@Tag("unit")
class OrderServiceTest {

    private final OrderRepository orders = mock(OrderRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final OrderService service = new OrderService(orders, products);

    private Product keyboard;
    private Product monitor;

    @BeforeEach
    void setUp() {
        keyboard = new Product(1L, "Klavye", Money.of("749.90"), 10);
        monitor = new Product(3L, "Monitör", Money.of("4999.00"), 5);
        when(products.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(keyboard, monitor));
        when(orders.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void insufficientStockChangesNothing() {
        var request = new CreateOrderRequest(List.of(
                new CreateOrderRequest.Item(1L, 2),
                new CreateOrderRequest.Item(3L, 6)));

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("INSUFFICIENT_STOCK");

        assertThat(keyboard.getStock()).isEqualTo(10);
        assertThat(monitor.getStock()).isEqualTo(5);
        verify(orders, never()).save(any());
    }

    @Test
    void createDecreasesStockAndComputesTotal() {
        var response = service.create(new CreateOrderRequest(List.of(
                new CreateOrderRequest.Item(1L, 2),
                new CreateOrderRequest.Item(3L, 1))));

        assertThat(response.totalAmount()).isEqualByComparingTo("6498.80");
        assertThat(keyboard.getStock()).isEqualTo(8);
        assertThat(monitor.getStock()).isEqualTo(4);
    }

    @Test
    void cancelRestoresStock() {
        Order order = new Order();
        order.addItem(1L, "Klavye", Money.of("749.90"), 4);
        when(orders.findById(7L)).thenReturn(Optional.of(order));

        service.cancel(7L);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(keyboard.getStock()).isEqualTo(14);
    }

    @Test
    void rejectedCancelDoesNotTouchStock() {
        Order order = new Order();
        order.addItem(1L, "Klavye", Money.of("749.90"), 4);
        order.pay();
        order.ship();
        when(orders.findById(8L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.cancel(8L)).isInstanceOf(InvalidStatusTransitionException.class);
        assertThat(keyboard.getStock()).isEqualTo(10);
    }
}
