package com.paatom.bankrest.dto;

import com.paatom.bankrest.enums.CardStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CardFilter {
    private UUID ownerId;
    private CardStatus status;
    private String q;
}