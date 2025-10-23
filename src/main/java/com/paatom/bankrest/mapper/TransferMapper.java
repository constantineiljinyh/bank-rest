package com.paatom.bankrest.mapper;

import com.paatom.bankrest.dto.TransferDTO;
import com.paatom.bankrest.entity.TransferEntity;


public class TransferMapper {
    public static TransferDTO toDto(TransferEntity t) {
        if (t == null) return null;
        return TransferDTO.builder()
                .id(t.getId())
                .fromCardMasked(t.getFromCard() != null ? t.getFromCard().getMaskedNumber() : null)
                .toCardMasked(t.getToCard() != null ? t.getToCard().getMaskedNumber() : null)
                .amount(t.getAmount())
                .createdAt(t.getCreatedAt())
                .build();
    }
}