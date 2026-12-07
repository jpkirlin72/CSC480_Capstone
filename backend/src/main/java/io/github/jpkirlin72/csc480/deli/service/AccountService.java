package io.github.jpkirlin72.csc480.deli.service;

import io.github.jpkirlin72.csc480.deli.dto.Api;
import io.github.jpkirlin72.csc480.deli.exception.ApiFault;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AccountService {
    private final JdbcClient db;
    private final PasswordEncoder passwords;

    AccountService(JdbcClient db, PasswordEncoder passwords) {
        this.db = db;
        this.passwords = passwords;
    }

    public List<Api.User> users() {
        return db.sql("select username, role from staff_user where active order by username")
                .query((row, n) -> new Api.User(row.getString("username"), Api.Role.valueOf(row.getString("role"))))
                .list();
    }

    public Api.User create(Api.UserInput input) {
        int written = insert(input.username(), input.password(), input.role());
        if (written == 0) throw ApiFault.conflict("That username already exists.");
        return new Api.User(input.username(), input.role());
    }

    public void ensureAccount(String username, String password, Api.Role role) {
        insert(username, password, role);
    }

    private int insert(String username, String password, Api.Role role) {
        if (password.length() < 10 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiFault.bad("Use a password of at least 10 characters and at most 72 UTF-8 bytes.");
        }
        return db.sql("""
                insert into staff_user(username, password_hash, role) values (?, ?, ?)
                on conflict (username) do nothing
                """).params(username, passwords.encode(password), role.name()).update();
    }
}
