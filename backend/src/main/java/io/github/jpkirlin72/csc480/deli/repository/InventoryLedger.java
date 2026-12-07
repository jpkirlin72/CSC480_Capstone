package io.github.jpkirlin72.csc480.deli.repository;

import io.github.jpkirlin72.csc480.deli.dto.Api;
import io.github.jpkirlin72.csc480.deli.exception.ApiFault;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class InventoryLedger {
    private static final String MOVEMENTS = """
            select m.*, i.name as item_name, i.unit
            from stock_movement m join inventory_item i on i.id = m.item_id
            """;

    private final JdbcClient db;
    private final ZoneId zone;

    InventoryLedger(JdbcClient db, @Value("${deli.store-zone}") String storeZone) {
        this.db = db;
        this.zone = ZoneId.of(storeZone);
    }

    public Api.Store store() { return new Api.Store(businessDateAt(Instant.now()), zone.getId()); }

    LocalDate businessDateAt(Instant timestamp) { return timestamp.atZone(zone).toLocalDate(); }

    public LocalDate requirePostingDate(LocalDate expected, Instant timestamp) {
        LocalDate actual = businessDateAt(timestamp);
        if (!actual.equals(expected)) {
            throw ApiFault.conflict("The store date changed. Refresh and verify the business date before posting.");
        }
        return actual;
    }

    public void lockWrites() {
        db.sql("select id from inventory_write_gate where id = 1 for update").query(Integer.class).single();
    }

    public void ensureAudit(LocalDate day) {
        db.sql("insert into daily_audit(business_date) values (?) on conflict do nothing").param(day).update();
    }

    public void invalidateOpenAuditsFrom(LocalDate day) {
        db.sql("update daily_audit set revision = revision + 1 where status = 'OPEN' and business_date >= ?")
                .param(day).update();
    }

    public void advanceOpenAudit(LocalDate day) {
        ensureAudit(day);
        int updated = db.sql("update daily_audit set revision = revision + 1 where business_date = ? and status = 'OPEN'")
                .param(day).update();
        if (updated == 0) throw ApiFault.conflict("The business day is finalized. Record new movements on the next business day.");
    }

    public Optional<UUID> replay(UUID requestId, String fingerprint) {
        return db.sql("select fingerprint, result_id from operation_request where request_id = ?")
                .param(requestId).query((rs, n) -> {
                    if (!fingerprint.equals(rs.getString("fingerprint"))) {
                        throw ApiFault.conflict("The request ID was already used for different data.");
                    }
                    return rs.getObject("result_id", UUID.class);
                }).optional();
    }

    public void remember(UUID requestId, String fingerprint, UUID result) {
        db.sql("insert into operation_request values (?, ?, ?)").params(requestId, fingerprint, result).update();
    }

    public static String fingerprint(Object... parts) {
        StringBuilder canonical = new StringBuilder();
        for (Object part : parts) {
            String value = String.valueOf(part);
            canonical.append(value.length()).append(':').append(value);
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public Api.Movement movement(UUID id) {
        return db.sql(MOVEMENTS + " where m.id = ?").param(id).query(InventoryLedger::movement).optional()
                .orElseThrow(() -> ApiFault.missing("Movement not found."));
    }

    public List<Api.Movement> dayMovements(LocalDate day) {
        return db.sql("""
                select m.*, coalesce(a.name, i.name) as item_name, i.unit
                from stock_movement m
                join inventory_item i on i.id = m.item_id
                left join audit_item a on a.business_date = m.business_date and a.item_id = m.item_id
                where m.business_date = ? order by m.entered_at, m.id
                """).param(day).query(InventoryLedger::movement).list();
    }

    public Api.Page<Api.Movement> history(UUID itemId, LocalDate date, Api.Kind kind, int page) {
        StringBuilder query = new StringBuilder(MOVEMENTS).append(" where true");
        var arguments = new ArrayList<Object>();
        if (itemId != null) { query.append(" and m.item_id = ?"); arguments.add(itemId); }
        if (date != null) { query.append(" and m.business_date = ?"); arguments.add(date); }
        if (kind != null) { query.append(" and m.kind = ?"); arguments.add(kind.name()); }
        query.append(" order by m.entered_at desc, m.id desc limit 51 offset ?");
        arguments.add(Math.max(0, page) * 50L);
        List<Api.Movement> result = db.sql(query.toString()).params(arguments).query(InventoryLedger::movement).list();
        return new Api.Page<>(result.subList(0, Math.min(50, result.size())), result.size() > 50);
    }

    public List<Api.Movement> recipeMovements(UUID batchId) {
        return db.sql(MOVEMENTS + " where m.recipe_batch_id = ? order by i.name, m.id")
                .param(batchId).query(InventoryLedger::movement).list();
    }

    public List<Api.Movement> shipmentMovements(List<UUID> shipmentIds) {
        return db.sql(MOVEMENTS + " where m.shipment_id in (:ids) order by i.name, m.id")
                .param("ids", shipmentIds).query(InventoryLedger::movement).list();
    }

    private static Api.Movement movement(ResultSet row, int n) throws SQLException {
        return new Api.Movement(row.getObject("id", UUID.class), row.getObject("item_id", UUID.class),
                row.getString("item_name"), row.getString("unit"), Api.Kind.valueOf(row.getString("kind")),
                row.getBigDecimal("delta"), row.getString("reason"), row.getString("author"),
                instant(row, "entered_at"), row.getObject("business_date", LocalDate.class),
                row.getString("status"), row.getObject("shipment_id", UUID.class),
                row.getObject("corrects_id", UUID.class));
    }

    public static Instant instant(ResultSet row, String column) throws SQLException {
        OffsetDateTime value = row.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
