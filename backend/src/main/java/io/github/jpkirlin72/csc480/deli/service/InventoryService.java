package io.github.jpkirlin72.csc480.deli.service;

import io.github.jpkirlin72.csc480.deli.dto.Api;
import io.github.jpkirlin72.csc480.deli.entity.InventoryItem;
import io.github.jpkirlin72.csc480.deli.exception.ApiFault;
import io.github.jpkirlin72.csc480.deli.repository.InventoryItemRepository;
import io.github.jpkirlin72.csc480.deli.repository.InventoryLedger;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {
    private final InventoryItemRepository items;
    private final InventoryLedger ledger;
    private final JdbcClient db;
    private final RecipePresets recipePresets;

    InventoryService(InventoryItemRepository items, InventoryLedger ledger, JdbcClient db, RecipePresets recipePresets) {
        this.items = items;
        this.ledger = ledger;
        this.db = db;
        this.recipePresets = recipePresets;
    }

    public Api.Store store() { return ledger.store(); }

    public List<Api.Item> items() {
        return items.findAllByOrderByNameAsc().stream().map(InventoryService::view).toList();
    }

    private static Api.Item view(InventoryItem item) {
        return new Api.Item(item.getId(), item.getName(), item.getUnit(), item.getQuantity(),
                item.getMinimumQuantity(), item.isActive(), item.getVersion());
    }

    @Transactional
    public Api.Item saveItem(UUID id, Api.ItemInput input) {
        ledger.lockWrites();
        LocalDate day = ledger.store().today();
        InventoryItem item = id == null
                ? new InventoryItem(input.name().trim(), input.unit().trim(), input.minimumQuantity(), day)
                : item(id);
        if (id != null) {
            if (input.version() == null) throw ApiFault.bad("Include the catalog item's displayed version.");
            if (!item.getVersion().equals(input.version())) {
                throw ApiFault.conflict("The catalog item changed. Refresh and reopen it before editing.");
            }
        }
        if (items.existsByNameIgnoreCaseAndIdNot(input.name().trim(), item.getId())) {
            throw ApiFault.conflict("An item with that name already exists.");
        }
        if (!item.getUnit().equals(input.unit().trim())) {
            throw ApiFault.bad("An item's measurement unit is fixed. Create a new item for a different unit.");
        }
        ledger.ensureAudit(day);
        ledger.invalidateOpenAuditsFrom(item.getCreatedOn());
        item.updateDetails(input.name().trim(), input.minimumQuantity(), input.active());
        return view(items.saveAndFlush(item));
    }

    @Transactional
    public Api.Movement record(Api.MovementInput input, String author, boolean manager) {
        if (input.kind() == Api.Kind.RECEIPT) throw ApiFault.bad("Record receipts on the Shipments screen.");
        boolean adjustment = input.kind() == Api.Kind.ADJUSTMENT;
        if (adjustment && !manager) throw new ApiFault(HttpStatus.FORBIDDEN, "Adjustments require a manager.");
        String note = input.note() == null ? "" : input.note().trim();
        BigDecimal quantity = input.quantity().stripTrailingZeros();
        String reason = switch (input.kind()) {
            case WASTE -> {
                if (input.wasteReason() == null) throw ApiFault.bad("Choose a waste reason.");
                yield input.wasteReason().name() + (note.isEmpty() ? "" : ": " + note);
            }
            case ADJUSTMENT -> {
                if (input.correctsId() == null || note.isBlank()) throw ApiFault.bad("Choose the original entry and give a correction reason.");
                yield note;
            }
            default -> note;
        };
        if ((adjustment && quantity.signum() == 0) || (!adjustment && quantity.signum() <= 0)) {
            throw ApiFault.bad(adjustment ? "Enter a nonzero correction." : "Enter a positive quantity.");
        }
        if (!adjustment && input.correctsId() != null) throw ApiFault.bad("Only adjustments can link an original entry.");
        if (input.kind() != Api.Kind.WASTE && input.wasteReason() != null) throw ApiFault.bad("A waste category only applies to waste.");

        ledger.lockWrites();
        String fingerprint = InventoryLedger.fingerprint("movement", author, input.itemId(), input.kind(),
                quantity.toPlainString(), reason, input.correctsId());
        var replay = ledger.replay(input.requestId(), fingerprint);
        if (replay.isPresent()) return ledger.movement(replay.get());

        if (adjustment && !input.itemId().equals(ledger.movement(input.correctsId()).itemId())) {
            throw ApiFault.bad("The correction must use the original item's unit.");
        }
        Instant postedAt = Instant.now();
        LocalDate day = ledger.requirePostingDate(input.businessDate(), postedAt);
        ledger.advanceOpenAudit(day);
        UUID id = apply(input.itemId(), input.itemVersion(), input.kind(), adjustment ? quantity : quantity.negate(),
                reason, author, day, postedAt.atOffset(ZoneOffset.UTC), null, input.correctsId(), null);
        ledger.remember(input.requestId(), fingerprint, id);
        return ledger.movement(id);
    }

    public List<Api.Recipe> recipes() {
        var presets = recipePresets.all();
        if (presets.isEmpty()) return List.of();
        var ingredientIds = presets.stream().flatMap(preset -> preset.ingredients().stream())
                .map(RecipePresets.Ingredient::itemId).distinct().toList();
        var catalog = items.findAllById(ingredientIds).stream()
                .collect(Collectors.toMap(InventoryItem::getId, item -> item));
        return presets.stream()
                .filter(preset -> preset.ingredients().stream().allMatch(line -> catalog.containsKey(line.itemId())))
                .map(preset -> new Api.Recipe(preset.id(), preset.name(), preset.ingredients().stream()
                        .map(line -> {
                            var item = catalog.get(line.itemId());
                            return new Api.RecipeIngredient(item.getId(), item.getName(), item.getUnit(), line.perServing());
                        }).toList())).toList();
    }

    @Transactional
    public Api.RecipeUse recordRecipe(Api.RecipeUseInput input, String author) {
        var versions = new HashMap<UUID, Long>();
        for (Api.RecipeUseLine line : input.lines()) {
            if (versions.put(line.itemId(), line.itemVersion()) != null) {
                throw ApiFault.bad("Use one line per recipe ingredient.");
            }
        }
        int servings = input.servings().intValueExact();
        var parts = new ArrayList<Object>();
        parts.addAll(List.of("recipe-use", author, input.recipeId(), servings));
        parts.addAll(versions.keySet().stream().sorted().toList());

        ledger.lockWrites();
        String fingerprint = InventoryLedger.fingerprint(parts.toArray());
        var replay = ledger.replay(input.requestId(), fingerprint);
        if (replay.isPresent()) return recipeUse(replay.get());

        var preset = recipePresets.find(input.recipeId());
        var selected = preset.ingredients().stream().filter(line -> versions.containsKey(line.itemId())).toList();
        if (selected.size() != versions.size()) throw ApiFault.bad("Select ingredients from the chosen recipe.");

        Instant postedAt = Instant.now();
        LocalDate day = ledger.requirePostingDate(input.businessDate(), postedAt);
        ledger.advanceOpenAudit(day);
        UUID batchId = input.requestId();
        ledger.remember(batchId, fingerprint, batchId);
        String reason = preset.name() + " (" + servings + (servings == 1 ? " serving)" : " servings)");
        for (var line : selected) {
            BigDecimal delta = line.perServing().multiply(input.servings()).negate();
            apply(line.itemId(), versions.get(line.itemId()), Api.Kind.USAGE, delta, reason, author, day,
                    postedAt.atOffset(ZoneOffset.UTC), null, null, batchId);
        }
        return recipeUse(batchId);
    }

    private Api.RecipeUse recipeUse(UUID batchId) {
        return new Api.RecipeUse(batchId, ledger.recipeMovements(batchId));
    }

    @Transactional
    public Api.Shipment receive(Api.ShipmentInput input, String author) {
        var lineItems = new HashSet<UUID>();
        var parts = new ArrayList<Object>();
        String reference = input.reference().trim();
        parts.addAll(List.of("shipment", author, reference));
        for (Api.ShipmentLineInput line : input.lines()) {
            if (!lineItems.add(line.itemId())) throw ApiFault.bad("Use one shipment line per item.");
            parts.addAll(List.of(line.itemId(), line.quantity().stripTrailingZeros().toPlainString()));
        }

        ledger.lockWrites();
        String fingerprint = InventoryLedger.fingerprint(parts.toArray());
        var replay = ledger.replay(input.requestId(), fingerprint);
        if (replay.isPresent()) return shipment(replay.get());
        Instant postedAt = Instant.now();
        LocalDate day = ledger.requirePostingDate(input.businessDate(), postedAt);
        ledger.advanceOpenAudit(day);

        UUID id = UUID.randomUUID();
        OffsetDateTime time = postedAt.atOffset(ZoneOffset.UTC);
        db.sql("insert into shipment(id, reference, author, received_at) values (?, ?, ?, ?)")
                .params(id, reference, author, time).update();
        for (Api.ShipmentLineInput line : input.lines()) {
            apply(line.itemId(), line.itemVersion(), Api.Kind.RECEIPT, line.quantity(),
                    "Shipment " + reference, author, day, time, id, null, null);
        }
        ledger.remember(input.requestId(), fingerprint, id);
        return shipment(id);
    }

    private UUID apply(UUID itemId, long version, Api.Kind kind, BigDecimal delta,
                       String reason, String author, LocalDate date, OffsetDateTime time,
                       UUID shipmentId, UUID correctsId, UUID recipeBatchId) {
        InventoryItem item = item(itemId);
        if (item.getVersion() != version) throw ApiFault.conflict("Stock changed. Refresh and review the entry.");
        if (!item.isActive() && kind != Api.Kind.ADJUSTMENT) throw ApiFault.bad("This item is inactive.");
        BigDecimal next = item.getQuantity().add(delta);
        if (next.signum() < 0) {
            throw ApiFault.conflict("Insufficient stock for " + item.getName() + ". Verify the quantity or correct the stock first.");
        }
        if (next.compareTo(new BigDecimal("99999999999.999")) > 0) throw ApiFault.bad("The resulting quantity is too large.");
        item.setQuantity(next);
        items.saveAndFlush(item);

        UUID id = UUID.randomUUID();
        db.sql("""
                insert into stock_movement
                (id,item_id,kind,delta,reason,author,entered_at,business_date,status,shipment_id,corrects_id,recipe_batch_id)
                values (?, ?, ?, ?, ?, ?, ?, ?, 'PENDING_REVIEW', ?, ?, ?)
                """).params(id, itemId, kind.name(), delta, reason, author, time, date, shipmentId, correctsId, recipeBatchId).update();
        return id;
    }

    private InventoryItem item(UUID id) {
        return items.findById(id).orElseThrow(() -> ApiFault.missing("Item not found."));
    }

    public Api.Page<Api.Movement> history(UUID itemId, LocalDate date, Api.Kind kind, int page) {
        return ledger.history(itemId, date, kind, page);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Api.Page<Api.Shipment> shipments(int page) {
        var headers = db.sql("select id, reference, author, received_at from shipment order by received_at desc, id desc limit 21 offset ?")
                .param(Math.max(0, page) * 20L).query(InventoryService::shipmentHeader).list();
        if (headers.isEmpty()) return new Api.Page<>(List.of(), false);

        var visible = headers.stream().limit(20).toList();
        var ids = visible.stream().map(ShipmentHeader::id).toList();
        var linesByShipment = ledger.shipmentMovements(ids).stream()
                .collect(Collectors.groupingBy(Api.Movement::shipmentId));
        return new Api.Page<>(visible.stream().map(header ->
                header.view(linesByShipment.getOrDefault(header.id(), List.of()))).toList(), headers.size() > 20);
    }

    private Api.Shipment shipment(UUID id) {
        var header = db.sql("select id, reference, author, received_at from shipment where id = ?").param(id)
                .query(InventoryService::shipmentHeader).single();
        return header.view(ledger.shipmentMovements(List.of(id)));
    }

    private static ShipmentHeader shipmentHeader(ResultSet row, int n) throws SQLException {
        return new ShipmentHeader(row.getObject("id", UUID.class), row.getString("reference"),
                row.getString("author"), InventoryLedger.instant(row, "received_at"));
    }

    private record ShipmentHeader(UUID id, String reference, String author, Instant receivedAt) {
        Api.Shipment view(List<Api.Movement> lines) {
            return new Api.Shipment(id, reference, author, receivedAt, lines);
        }
    }
}
