package com.paatom.bankrest.mapper;

import com.paatom.bankrest.dto.CardDTO;
import com.paatom.bankrest.entity.CardEntity;

public class CardMapper {
    public static CardDTO toDto(CardEntity e) {
        if (e == null) return null;
        return CardDTO.builder()
                .id(e.getId())
                .maskedNumber(e.getMaskedNumber())
                .ownerUsername(e.getOwner() != null ? e.getOwner().getUsername() : null)
                .expiryDate(e.getExpiryDate())
                .status(e.getStatus())
                .balance(e.getBalance())
                .build();
    }
}