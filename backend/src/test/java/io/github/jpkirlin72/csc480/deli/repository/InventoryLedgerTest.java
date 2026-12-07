package io.github.jpkirlin72.csc480.deli.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jpkirlin72.csc480.deli.exception.ApiFault;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class InventoryLedgerTest {
    private final InventoryLedger ledger =
            new InventoryLedger(JdbcClient.create(new DriverManagerDataSource()), "America/Denver");

    @Test
    void rejectsAFormFromThePreviousBusinessDayAtMidnight() {
        LocalDate previousDay = LocalDate.of(2026, 11, 29);
        LocalDate newDay = previousDay.plusDays(1);
        Instant midnightInDenver = Instant.parse("2026-11-30T07:00:00Z");

        assertEquals(previousDay, ledger.requirePostingDate(previousDay, midnightInDenver.minusSeconds(1)));
        assertEquals(newDay, ledger.requirePostingDate(newDay, midnightInDenver));
        ApiFault fault = assertThrows(ApiFault.class, () -> ledger.requirePostingDate(previousDay, midnightInDenver));
        assertEquals(HttpStatus.CONFLICT, fault.getStatus());
    }
}
