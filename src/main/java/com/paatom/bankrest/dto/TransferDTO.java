package com.paatom.bankrest.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransferDTO {
    private UUID id;
    private String fromCardMasked;
    private String toCardMasked;
    private BigDecimal amount;
    private Instant createdAt;
}