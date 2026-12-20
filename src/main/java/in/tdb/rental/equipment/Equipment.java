package in.tdb.rental.equipment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "equipment")
public class Equipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(name = "daily_rate", nullable = false)
    private BigDecimal dailyRate;

    @Column(name = "total_quantity", nullable = false)
    private int totalQuantity;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Equipment() {
    }

    public Equipment(String name, BigDecimal dailyRate, int totalQuantity, boolean active, Instant createdAt) {
        this.name = name;
        this.dailyRate = dailyRate;
        this.totalQuantity = totalQuantity;
        this.active = active;
        this.createdAt = createdAt;
    }

    public void update(String name, BigDecimal dailyRate, int totalQuantity, boolean active) {
        this.name = name;
        this.dailyRate = dailyRate;
        this.totalQuantity = totalQuantity;
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getDailyRate() {
        return dailyRate;
    }

    public int getTotalQuantity() {
        return totalQuantity;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
