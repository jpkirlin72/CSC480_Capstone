package io.github.jpkirlin72.csc480.deli;

import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class Accounts {
    private final JdbcClient db;
    private final PasswordEncoder passwords;

    Accounts(JdbcClient db, PasswordEncoder passwords) {
        this.db = db;
        this.passwords = passwords;
    }

    @GetMapping("/csrf")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void csrf(CsrfToken token) { token.getToken(); }

    @GetMapping("/me")
    Api.User me(Authentication auth) {
        String role = auth.getAuthorities().iterator().next().getAuthority();
        return new Api.User(auth.getName(), Api.Role.valueOf(role.substring("ROLE_".length())));
    }

    @GetMapping("/users")
    List<Api.User> users() {
        return db.sql("select username, role from staff_user where active order by username")
                .query((row, n) -> new Api.User(row.getString("username"), Api.Role.valueOf(row.getString("role"))))
                .list();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    Api.User create(@Valid @RequestBody Api.UserInput input) {
        validatePassword(input.password());
        int written = db.sql("""
                insert into staff_user(username, password_hash, role) values (?, ?, ?)
                on conflict (username) do nothing
                """).params(input.username(), passwords.encode(input.password()), input.role().name()).update();
        if (written == 0) throw ApiFault.conflict("That username already exists.");
        return new Api.User(input.username(), input.role());
    }

    static void validatePassword(String value) {
        if (value.length() < 10 || value.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiFault.bad("Use a password of at least 10 characters and at most 72 UTF-8 bytes.");
        }
    }
}

@Component
class StartingData implements ApplicationRunner {
    private final JdbcClient db;
    private final PasswordEncoder passwords;
    private final Environment environment;
    private final String adminPassword;
    private final InventoryLedger ledger;

    StartingData(JdbcClient db, PasswordEncoder passwords, Environment environment, InventoryLedger ledger,
                 @Value("${DELI_ADMIN_PASSWORD:}") String adminPassword) {
        this.db = db;
        this.passwords = passwords;
        this.environment = environment;
        this.adminPassword = adminPassword;
        this.ledger = ledger;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!adminPassword.isBlank()) {
            Accounts.validatePassword(adminPassword);
            insertUser("admin", adminPassword, Api.Role.GENERAL_MANAGER);
        }
        if (environment.acceptsProfiles(Profiles.of("demo"))) {
            // Use only with a separate local demo database.
            insertUser("admin", "DeliDemo-2026", Api.Role.GENERAL_MANAGER);
            insertUser("manager", "DeliDemo-2026", Api.Role.SHIFT_MANAGER);
            insertUser("employee", "DeliDemo-2026", Api.Role.EMPLOYEE);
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

    private void insertUser(String username, String password, Api.Role role) {
        db.sql("""
                insert into staff_user(username, password_hash, role) values (?, ?, ?)
                on conflict (username) do nothing
                """).params(username, passwords.encode(password), role.name()).update();
    }
}
