package io.github.jpkirlin72.csc480.deli.config;

import io.github.jpkirlin72.csc480.deli.dto.Api;
import io.github.jpkirlin72.csc480.deli.repository.InventoryLedger;
import io.github.jpkirlin72.csc480.deli.service.AccountService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class StartingData implements ApplicationRunner {
    private final JdbcClient db;
    private final AccountService accounts;
    private final Environment environment;
    private final String adminPassword;
    private final InventoryLedger ledger;

    StartingData(JdbcClient db, AccountService accounts, Environment environment, InventoryLedger ledger,
                 @Value("${DELI_ADMIN_PASSWORD:}") String adminPassword) {
        this.db = db;
        this.accounts = accounts;
        this.environment = environment;
        this.adminPassword = adminPassword;
        this.ledger = ledger;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!adminPassword.isBlank()) {
            accounts.ensureAccount("admin", adminPassword, Api.Role.GENERAL_MANAGER);
        }
        if (environment.acceptsProfiles(Profiles.of("demo"))) {
            // Use only with a separate local demo database.
            accounts.ensureAccount("admin", "DeliDemo-2026", Api.Role.GENERAL_MANAGER);
            accounts.ensureAccount("manager", "DeliDemo-2026", Api.Role.SHIFT_MANAGER);
            accounts.ensureAccount("employee", "DeliDemo-2026", Api.Role.EMPLOYEE);
            seedDemoInventory();
        }
    }

    private void seedDemoInventory() {
        ledger.lockWrites();
        var day = ledger.store().today();
        int added = db.sql("""
                insert into inventory_item(id, name, unit, created_on, opening_quantity, quantity, minimum_quantity)
                select id::uuid, name, unit, :day, quantity, quantity, minimum
                from (values
                    ('00000000-0000-0000-0000-000000000101', 'Turkey',          'lb',     100, 10),
                    ('00000000-0000-0000-0000-000000000102', 'Provolone',       'lb',      30,  5),
                    ('00000000-0000-0000-0000-000000000103', 'Roast Beef',      'lb',      24,  8),
                    ('00000000-0000-0000-0000-000000000104', 'Ham',             'lb',      34,  8),
                    ('00000000-0000-0000-0000-000000000105', 'Salami',          'lb',      18,  6),
                    ('00000000-0000-0000-0000-000000000106', 'Swiss Cheese',    'lb',      19,  5),
                    ('00000000-0000-0000-0000-000000000107', 'Cheddar Cheese',  'lb',       4,  6),
                    ('00000000-0000-0000-0000-000000000108', 'Hoagie Rolls',    'each',    72, 24),
                    ('00000000-0000-0000-0000-000000000109', 'Sourdough Bread', 'loaf',    14,  5),
                    ('00000000-0000-0000-0000-000000000110', 'Romaine Lettuce', 'lb',       6,  8),
                    ('00000000-0000-0000-0000-000000000111', 'Tomatoes',        'lb',      21,  8),
                    ('00000000-0000-0000-0000-000000000112', 'Dill Pickles',    'jar',     10,  3),
                    ('00000000-0000-0000-0000-000000000113', 'Mayonnaise',      'jar',      7,  3),
                    ('00000000-0000-0000-0000-000000000114', 'Yellow Mustard',  'bottle',   6,  2),
                    ('00000000-0000-0000-0000-000000000115', 'Potato Chips',    'bag',     48, 12),
                    ('00000000-0000-0000-0000-000000000116', 'Bottled Water',   'bottle',  36, 12)
                ) as catalog(id, name, unit, quantity, minimum)
                on conflict do nothing
                """).param("day", day).update();
        if (added > 0) {
            ledger.ensureAudit(day);
            ledger.invalidateOpenAuditsFrom(day);
        }
    }
}
