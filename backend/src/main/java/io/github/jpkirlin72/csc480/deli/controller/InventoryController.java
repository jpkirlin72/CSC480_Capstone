package io.github.jpkirlin72.csc480.deli.controller;

import io.github.jpkirlin72.csc480.deli.dto.Api;
import io.github.jpkirlin72.csc480.deli.service.InventoryService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class InventoryController {
    private final InventoryService inventory;

    InventoryController(InventoryService inventory) {
        this.inventory = inventory;
    }

    @GetMapping("/store")
    Api.Store store() { return inventory.store(); }

    @GetMapping("/items")
    List<Api.Item> items() { return inventory.items(); }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    Api.Item createItem(@Valid @RequestBody Api.ItemInput input) { return inventory.saveItem(null, input); }

    @PutMapping("/items/{id}")
    Api.Item updateItem(@PathVariable UUID id, @Valid @RequestBody Api.ItemInput input) {
        return inventory.saveItem(id, input);
    }

    @GetMapping("/stock-movements")
    Api.Page<Api.Movement> history(@RequestParam(required = false) UUID itemId,
            @RequestParam(required = false) LocalDate date, @RequestParam(required = false) Api.Kind kind,
            @RequestParam(defaultValue = "0") int page) {
        return inventory.history(itemId, date, kind, page);
    }

    @PostMapping("/stock-movements")
    @ResponseStatus(HttpStatus.CREATED)
    Api.Movement record(@Valid @RequestBody Api.MovementInput input, Authentication auth) {
        boolean manager = auth.getAuthorities().stream().anyMatch(a ->
                a.getAuthority().equals("ROLE_SHIFT_MANAGER") || a.getAuthority().equals("ROLE_GENERAL_MANAGER"));
        return inventory.record(input, auth.getName(), manager);
    }

    @GetMapping("/recipes")
    List<Api.Recipe> recipes() { return inventory.recipes(); }

    @PostMapping("/recipe-uses")
    @ResponseStatus(HttpStatus.CREATED)
    Api.RecipeUse recordRecipe(@Valid @RequestBody Api.RecipeUseInput input, Authentication auth) {
        return inventory.recordRecipe(input, auth.getName());
    }

    @GetMapping("/shipments")
    Api.Page<Api.Shipment> shipments(@RequestParam(defaultValue = "0") int page) {
        return inventory.shipments(page);
    }

    @PostMapping("/shipments")
    @ResponseStatus(HttpStatus.CREATED)
    Api.Shipment receive(@Valid @RequestBody Api.ShipmentInput input, Authentication auth) {
        return inventory.receive(input, auth.getName());
    }
}
