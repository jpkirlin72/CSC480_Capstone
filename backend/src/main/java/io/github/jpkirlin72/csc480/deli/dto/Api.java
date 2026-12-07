package io.github.jpkirlin72.csc480.deli.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class Api {
    private Api() {}

    public enum Role { EMPLOYEE, SHIFT_MANAGER, GENERAL_MANAGER }
    public enum Kind { RECEIPT, USAGE, WASTE, ADJUSTMENT }
    public enum WasteReason { DAMAGE, SPOILAGE, CONTAMINATION, OTHER }

    public record Item(UUID id, String name, String unit, BigDecimal quantity,
                       BigDecimal minimumQuantity, boolean active, long version) {}

    public record ItemInput(@NotBlank @Size(max = 120) String name,
                            @NotBlank @Size(max = 24) String unit,
                            @NotNull @PositiveOrZero @Digits(integer = 11, fraction = 3) BigDecimal minimumQuantity,
                            @NotNull Boolean active, @PositiveOrZero Long version) {}

    public record MovementInput(@NotNull UUID requestId, @NotNull UUID itemId,
                                @NotNull LocalDate businessDate, @NotNull Kind kind,
                                @NotNull @Digits(integer = 11, fraction = 3) BigDecimal quantity,
                                @NotNull @PositiveOrZero Long itemVersion, WasteReason wasteReason,
                                @Size(max = 200) String note, UUID correctsId) {}

    public record ShipmentInput(@NotNull UUID requestId, @NotNull LocalDate businessDate,
                                @NotBlank @Size(max = 120) String reference,
                                @NotEmpty @Size(max = 50) List<@NotNull @Valid ShipmentLineInput> lines) {}
    public record ShipmentLineInput(@NotNull UUID itemId, @NotNull @PositiveOrZero Long itemVersion,
                                    @NotNull @Positive @Digits(integer = 11, fraction = 3) BigDecimal quantity) {}

    public record Recipe(String id, String name, List<RecipeIngredient> ingredients) {}
    public record RecipeIngredient(UUID itemId, String itemName, String unit, BigDecimal perServing) {}
    public record RecipeUseInput(@NotNull UUID requestId, @NotNull LocalDate businessDate,
                                 @NotBlank @Size(max = 40) String recipeId,
                                 @NotNull @Min(1) @Max(100) @Digits(integer = 3, fraction = 0) BigDecimal servings,
                                 @NotEmpty @Size(max = 10) List<@NotNull @Valid RecipeUseLine> lines) {}
    public record RecipeUseLine(@NotNull UUID itemId, @NotNull @PositiveOrZero Long itemVersion) {}
    public record RecipeUse(UUID id, List<Movement> movements) {}

    public record Movement(UUID id, UUID itemId, String itemName, String unit, Kind kind,
                           BigDecimal delta, String reason, String author, Instant enteredAt,
                           LocalDate businessDate, String status, UUID shipmentId, UUID correctsId) {}
    public record Shipment(UUID id, String reference, String author, Instant receivedAt, List<Movement> lines) {}
    public record Page<T>(List<T> entries, boolean hasNext) {}

    public record AuditRow(UUID itemId, String name, String unit, BigDecimal opening,
                           BigDecimal receipts, BigDecimal usage, BigDecimal waste, BigDecimal corrections,
                           BigDecimal expected, BigDecimal actual, String note) {}
    public record Audit(LocalDate date, long revision, String status, String reviewer,
                        Instant finalizedAt, List<AuditRow> rows, List<Movement> movements) {}
    public record AuditInput(@NotNull @PositiveOrZero Long revision,
                             @NotNull @Size(max = 10000) List<@NotNull @Valid Count> counts) {}
    public record Count(@NotNull UUID itemId,
                        @NotNull @PositiveOrZero @Digits(integer = 11, fraction = 3) BigDecimal actual,
                        @Size(max = 240) String note) {}

    public record Store(LocalDate today, String zone) {}
    public record User(String username, Role role) {}
    public record UserInput(@NotBlank @Pattern(regexp = "[a-z0-9][a-z0-9._-]{2,63}") String username,
                            @NotBlank @Size(min = 10, max = 72) String password, @NotNull Role role) {}
}
