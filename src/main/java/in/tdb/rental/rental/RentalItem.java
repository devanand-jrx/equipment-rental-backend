package in.tdb.rental.rental;

import in.tdb.rental.equipment.Equipment;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "rental_item")
public class RentalItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rental_id", nullable = false)
    private Rental rental;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "daily_rate", nullable = false)
    private BigDecimal dailyRate;

    @Column(name = "line_charge", nullable = false)
    private BigDecimal lineCharge;

    protected RentalItem() {
    }

    RentalItem(Rental rental, Equipment equipment, int quantity, long rentalDays) {
        this.rental = rental;
        this.equipment = equipment;
        this.quantity = quantity;
        this.dailyRate = equipment.getDailyRate();
        this.lineCharge = dailyRate.multiply(BigDecimal.valueOf(quantity)).multiply(BigDecimal.valueOf(rentalDays));
    }

    public Long getId() {
        return id;
    }

    public Equipment getEquipment() {
        return equipment;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getDailyRate() {
        return dailyRate;
    }

    public BigDecimal getLineCharge() {
        return lineCharge;
    }
}
