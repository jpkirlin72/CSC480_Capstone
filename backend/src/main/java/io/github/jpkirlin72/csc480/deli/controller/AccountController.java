package io.github.jpkirlin72.csc480.deli.controller;

import io.github.jpkirlin72.csc480.deli.dto.Api;
import io.github.jpkirlin72.csc480.deli.service.AccountService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class AccountController {
    private final AccountService accounts;

    AccountController(AccountService accounts) {
        this.accounts = accounts;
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
    List<Api.User> users() { return accounts.users(); }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    Api.User create(@Valid @RequestBody Api.UserInput input) {
        return accounts.create(input);
    }
}
