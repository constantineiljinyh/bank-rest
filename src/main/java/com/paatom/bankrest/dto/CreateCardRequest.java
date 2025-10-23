package com.paatom.bankrest.dto;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateCardRequest {
        @Schema(description = "Номер карты (16 цифр, проходит Luhn-проверку)", example = "4111111111111111")
        @NotBlank(message = "Card number is required")
        @Pattern(regexp = "\\d{16}", message = "Card number must be 16 digits")
        private String cardNumber;

        @NotNull(message = "Owner ID is required")
        private UUID ownerId;

        @NotNull(message = "Expiry date is required")
        private LocalDate expiryDate;

        @DecimalMin(value = "0.0", message = "Initial balance must be non-negative")
        private BigDecimal initialBalance;
}