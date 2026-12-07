package edu.csuglobal.deli;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryItemRepository extends JpaRepository<InventoryItem, UUID> {
    List<InventoryItem> findAllByOrderByNameAsc();
    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);
}
