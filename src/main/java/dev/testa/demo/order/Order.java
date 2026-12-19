package dev.testa.demo.order;

import dev.testa.demo.common.Money;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.PENDING;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<OrderItem> items = new ArrayList<>();

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount = Money.zero();

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    public Order() {
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
    }

    public void addItem(Long productId, String productName, BigDecimal unitPrice, int quantity) {
        requireStatus(OrderStatus.PENDING, OrderStatus.PENDING);
        items.add(new OrderItem(this, productId, productName, unitPrice, quantity));
        totalAmount = calculateTotal();
    }

    public BigDecimal calculateTotal() {
        return items.stream()
                .map(OrderItem::getLineTotal)
                .reduce(Money.zero(), BigDecimal::add);
    }

    /** Ödemeyi simüle eder: PENDING → PAID. */
    public void pay() {
        transitionTo(OrderStatus.PAID);
    }

    /** Yalnızca ödenmiş sipariş gönderilir: PAID → SHIPPED. */
    public void ship() {
        transitionTo(OrderStatus.SHIPPED);
    }

    /** PENDING veya PAID sipariş iptal edilir. Stok iadesi servis katmanında yapılır. */
    public void cancel() {
        transitionTo(OrderStatus.CANCELLED);
    }

    private void transitionTo(OrderStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidStatusTransitionException(status, target);
        }
        status = target;
        updatedAt = Instant.now();
    }

    private void requireStatus(OrderStatus expected, OrderStatus target) {
        if (status != expected) {
            throw new InvalidStatusTransitionException(status, target);
        }
    }

    public Long getId() {
        return id;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
