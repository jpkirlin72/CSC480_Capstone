package io.github.jpkirlin72.csc480.deli.controller;

import io.github.jpkirlin72.csc480.deli.dto.Api;
import io.github.jpkirlin72.csc480.deli.service.AuditService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/audits")
class AuditController {
    private final AuditService audits;

    AuditController(AuditService audits) { this.audits = audits; }

    @GetMapping("/{day}")
    Api.Audit audit(@PathVariable LocalDate day) { return audits.get(day); }

    @PostMapping("/{day}/finalize")
    Api.Audit finalizeDay(@PathVariable LocalDate day, @Valid @RequestBody Api.AuditInput input, Authentication auth) {
        return audits.finalizeDay(day, input, auth.getName());
    }
}
