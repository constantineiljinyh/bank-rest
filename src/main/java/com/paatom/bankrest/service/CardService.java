package com.paatom.bankrest.service;

import com.paatom.bankrest.dto.CardFilter;
import com.paatom.bankrest.dto.CreateCardRequest;
import com.paatom.bankrest.dto.CardDTO;
import com.paatom.bankrest.entity.CardEntity;
import com.paatom.bankrest.enums.CardStatus;
import org.springframework.data.domain.Page;

import java.util.UUID;

public interface CardService {
    CardDTO create(CreateCardRequest req);

    void delete(UUID cardId);

    CardDTO get(UUID cardId);
    Page<CardDTO> find(CardFilter filter, int page, int size, String sort);

    CardDTO updateStatus(UUID cardId, CardStatus status);

    CardEntity getEntity(UUID cardId);
}