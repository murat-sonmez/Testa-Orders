package dev.testa.demo.product;

import dev.testa.demo.common.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;

@Entity
@Table(name = "products")
public class Product {

    /** Ürün kimlikleri sabittir (katalog tohum verisi), bu yüzden üretilmez. */
    @Id
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private int stock;

    @Version
    private Long version;

    protected Product() {
    }

    public Product(Long id, String name, BigDecimal price, int stock) {
        if (stock < 0) {
            throw new IllegalArgumentException("Stok negatif olamaz");
        }
        this.id = id;
        this.name = name;
        this.price = Money.normalize(price);
        this.stock = stock;
    }

    public boolean hasStock(int quantity) {
        return stock >= quantity;
    }

    public void decreaseStock(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Miktar pozitif olmalı");
        }
        if (!hasStock(quantity)) {
            throw new IllegalStateException("Yetersiz stok: ürün " + id);
        }
        stock -= quantity;
    }

    public void increaseStock(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Miktar pozitif olmalı");
        }
        stock += quantity;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getStock() {
        return stock;
    }
}
