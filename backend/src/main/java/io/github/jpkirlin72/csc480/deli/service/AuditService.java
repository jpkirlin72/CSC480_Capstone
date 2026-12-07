package io.github.jpkirlin72.csc480.deli.service;

import io.github.jpkirlin72.csc480.deli.dto.Api;
import io.github.jpkirlin72.csc480.deli.exception.ApiFault;
import io.github.jpkirlin72.csc480.deli.repository.InventoryLedger;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {
    private final JdbcClient db;
    private final InventoryLedger ledger;

    AuditService(JdbcClient db, InventoryLedger ledger) {
        this.db = db;
        this.ledger = ledger;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Api.Audit get(LocalDate day) {
        validateDate(day);
        return snapshot(day);
    }

    @Transactional
    public Api.Audit finalizeDay(LocalDate day, Api.AuditInput input, String reviewer) {
        validateDate(day);
        ledger.lockWrites();
        ledger.ensureAudit(day);
        Api.Audit audit = snapshot(day);
        if (audit.revision() != input.revision()) {
            throw ApiFault.conflict("New activity arrived. Refresh the audit and review it again.");
        }

        var counts = new HashMap<UUID, Api.Count>();
        for (Api.Count count : input.counts()) {
            if (counts.put(count.itemId(), count) != null) {
                throw ApiFault.bad("Enter one count per item.");
            }
        }
        if (audit.status().equals("FINALIZED")) {
            if (!matchesSavedCounts(audit, counts)) throw ApiFault.conflict("This audit is already finalized.");
            return audit;
        }
        for (Api.AuditRow row : audit.rows()) {
            Api.Count count = counts.remove(row.itemId());
            String note = count == null ? "" : note(count);
            if (count != null && row.expected().compareTo(count.actual()) != 0 && note.isBlank()) {
                throw ApiFault.bad("Explain the discrepancy for " + row.name() + " before finalizing.");
            }
            db.sql("""
                    insert into audit_item
                    (business_date,item_id,name,unit,opening,receipts,usage,waste,corrections,expected,actual_quantity,note)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """).params(day, row.itemId(), row.name(), row.unit(), row.opening(), row.receipts(), row.usage(),
                    row.waste(), row.corrections(), row.expected(), count == null ? null : count.actual(), note).update();
        }
        if (!counts.isEmpty()) throw ApiFault.bad("A count refers to an unknown item.");

        db.sql("update stock_movement set status = 'REVIEWED' where business_date = ? and status = 'PENDING_REVIEW'")
                .param(day).update();
        db.sql("update daily_audit set status = 'FINALIZED', reviewer = ?, finalized_at = now() where business_date = ?")
                .params(reviewer, day).update();
        return snapshot(day);
    }

    private boolean matchesSavedCounts(Api.Audit audit, HashMap<UUID, Api.Count> counts) {
        for (Api.AuditRow row : audit.rows()) {
            Api.Count count = counts.remove(row.itemId());
            if (row.actual() == null ? count != null
                    : count == null || row.actual().compareTo(count.actual()) != 0 || !row.note().equals(note(count))) {
                return false;
            }
        }
        return counts.isEmpty();
    }

    private String note(Api.Count count) { return count.note() == null ? "" : count.note().trim(); }

    private void validateDate(LocalDate day) {
        if (day.isAfter(ledger.store().today())) throw ApiFault.bad("The audit date cannot be in the future.");
    }

    private Api.Audit snapshot(LocalDate day) {
        AuditState state = db.sql("select revision,status,reviewer,finalized_at from daily_audit where business_date = ?")
                .param(day).query((r,n) -> new AuditState(r.getLong("revision"), r.getString("status"),
                        r.getString("reviewer"), InventoryLedger.instant(r,"finalized_at"))).optional()
                .orElse(new AuditState(0, "OPEN", null, null));
        var rows = state.status().equals("FINALIZED")
                ? db.sql("select * from audit_item where business_date = ? order by name")
                    .param(day).query(AuditService::row).list()
                : db.sql("""
                select i.id as item_id, i.name, i.unit,
                  i.opening_quantity + coalesce(sum(m.delta) filter (where m.business_date < :day), 0) as opening,
                  coalesce(sum(m.delta) filter (where m.business_date = :day and m.kind = 'RECEIPT'), 0) as receipts,
                  -coalesce(sum(m.delta) filter (where m.business_date = :day and m.kind = 'USAGE'), 0) as usage,
                  -coalesce(sum(m.delta) filter (where m.business_date = :day and m.kind = 'WASTE'), 0) as waste,
                  coalesce(sum(m.delta) filter (where m.business_date = :day and m.kind = 'ADJUSTMENT'), 0) as corrections,
                  i.opening_quantity + coalesce(sum(m.delta), 0) as expected,
                  null::numeric as actual_quantity, null::text as note
                from inventory_item i
                left join stock_movement m on m.item_id = i.id and m.business_date <= :day
                where i.created_on <= :day
                group by i.id
                order by i.name
                """).param("day", day).query(AuditService::row).list();
        return new Api.Audit(day, state.revision(), state.status(), state.reviewer(), state.finalizedAt(),
                rows, ledger.dayMovements(day));
    }

    private static Api.AuditRow row(ResultSet r, int n) throws SQLException {
        return new Api.AuditRow(r.getObject("item_id", UUID.class), r.getString("name"), r.getString("unit"),
                r.getBigDecimal("opening"), r.getBigDecimal("receipts"), r.getBigDecimal("usage"),
                r.getBigDecimal("waste"), r.getBigDecimal("corrections"), r.getBigDecimal("expected"),
                r.getBigDecimal("actual_quantity"), r.getString("note"));
    }

    private record AuditState(long revision, String status, String reviewer, Instant finalizedAt) {}
}
