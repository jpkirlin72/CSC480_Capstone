package io.github.jpkirlin72.csc480.deli.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "inventory_item")
public class InventoryItem {
    @Id
    private UUID id;
    private String name;
    private String unit;
    private LocalDate createdOn;
    private BigDecimal openingQuantity;
    private BigDecimal quantity;
    private BigDecimal minimumQuantity;
    private boolean active;
    @Version
    private Long version;

    protected InventoryItem() {}

    public InventoryItem(String name, String unit, BigDecimal minimum, LocalDate createdOn) {
        this.createdOn = createdOn;
        this.id = UUID.randomUUID();
        this.name = name;
        this.unit = unit;
        this.minimumQuantity = minimum;
        this.openingQuantity = BigDecimal.ZERO;
        this.quantity = BigDecimal.ZERO;
        this.active = true;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getUnit() { return unit; }
    public LocalDate getCreatedOn() { return createdOn; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getMinimumQuantity() { return minimumQuantity; }
    public boolean isActive() { return active; }
    public Long getVersion() { return version; }

    public void updateDetails(String name, BigDecimal minimumQuantity, boolean active) {
        this.name = name;
        this.minimumQuantity = minimumQuantity;
        this.active = active;
    }

    public void setQuantity(BigDecimal quantity) {
        this.quantity = quantity;
    }
}
