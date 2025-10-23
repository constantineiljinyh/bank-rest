package com.paatom.bankrest.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransferRequest {

    @NotNull(message = "From card ID is required")
    private UUID fromCardId;

    @NotNull(message = "To card ID is required")
    private UUID toCardId;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    private BigDecimal amount;

    public boolean isSelfTransfer() {
        return fromCardId != null && fromCardId.equals(toCardId);
    }
}