package io.github.jpkirlin72.csc480.deli;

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
    @Id UUID id;
    String name;
    String unit;
    LocalDate createdOn;
    BigDecimal openingQuantity;
    BigDecimal quantity;
    BigDecimal minimumQuantity;
    boolean active;
    @Version Long version;

    protected InventoryItem() {}

    InventoryItem(String name, String unit, BigDecimal minimum, LocalDate createdOn) {
        this.createdOn = createdOn;
        this.id = UUID.randomUUID();
        this.name = name;
        this.unit = unit;
        this.minimumQuantity = minimum;
        this.openingQuantity = BigDecimal.ZERO;
        this.quantity = BigDecimal.ZERO;
        this.active = true;
    }

    Api.Item view() {
        return new Api.Item(id, name, unit, quantity, minimumQuantity, active, version);
    }
}
