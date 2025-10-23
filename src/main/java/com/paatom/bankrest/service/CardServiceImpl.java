package com.paatom.bankrest.service;

import com.paatom.bankrest.dto.CardDTO;
import com.paatom.bankrest.dto.CardFilter;
import com.paatom.bankrest.dto.CreateCardRequest;
import com.paatom.bankrest.entity.CardEntity;
import com.paatom.bankrest.entity.UserEntity;
import com.paatom.bankrest.enums.CardStatus;
import com.paatom.bankrest.exception.NotFoundException;
import com.paatom.bankrest.exception.ValidationException;
import com.paatom.bankrest.mapper.CardMapper;
import com.paatom.bankrest.repository.CardDao;
import com.paatom.bankrest.repository.UserDao;
import com.paatom.bankrest.util.CardNumberUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.UUID;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class CardServiceImpl implements CardService {

    private final CardDao cards;
    private final UserDao users;
    private final CardCryptoService crypto;

    @Override
    public CardDTO create(CreateCardRequest req) {
        log.info("Создание карты для владельца ID={} с номером={}", req.getOwnerId(), req.getCardNumber());

        UserEntity owner = users.findById(req.getOwnerId())
                .orElseThrow(() -> {
                    log.error("Ошибка: владелец не найден: {}", req.getOwnerId());
                    return new NotFoundException("Owner not found: " + req.getOwnerId());
                });

        String raw = normalize(req.getCardNumber());
        if (!raw.matches("\\d{16}")) {
            log.warn("Некорректный номер карты: '{}'", raw);
            throw new ValidationException("Card number must be 16 digits");
        }
        if (!luhnValid(raw)) {
            log.warn("Ошибка Luhn-проверки для карты: '{}'", raw);
            throw new ValidationException("Card number failed Luhn check");
        }
        if (req.getExpiryDate() == null || isExpired(req.getExpiryDate())) {
            log.warn("Некорректная дата истечения срока: {}", req.getExpiryDate());
            throw new ValidationException("Card expiry date is invalid or already expired");
        }

        String enc = crypto.encrypt(raw);
        String mask = CardNumberUtils.mask(raw);

        BigDecimal initial = req.getInitialBalance() == null
                ? BigDecimal.ZERO
                : req.getInitialBalance().setScale(2, RoundingMode.HALF_UP);

        CardEntity entity = CardEntity.builder()
                .encryptedNumber(enc)
                .maskedNumber(mask)
                .owner(owner)
                .expiryDate(req.getExpiryDate())
                .status(CardStatus.ACTIVE)
                .balance(initial)
                .build();

        CardEntity saved = cards.save(entity);
        log.info("Карта успешно создана: id={}, маска={}", saved.getId(), mask);
        return CardMapper.toDto(saved);
    }

    @Override
    public void delete(UUID cardId) {
        log.info("Удаление карты id={}", cardId);
        if (!cards.existsById(cardId)) {
            log.error("Ошибка: карта не найдена для удаления: {}", cardId);
            throw new NotFoundException("Card not found: " + cardId);
        }
        cards.deleteById(cardId);
        log.info("Карта успешно удалена: {}", cardId);
    }

    @Override
    @Transactional(readOnly = true)
    public CardDTO get(UUID cardId) {
        log.debug("Получение карты id={}", cardId);
        return CardMapper.toDto(getEntity(cardId));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CardDTO> find(CardFilter filter, int page, int size, String sort) {
        log.debug("Поиск карт: owner={}, status={}, q='{}', page={}, size={}, sort={}",
                filter.getOwnerId(), filter.getStatus(), filter.getQ(), page, size, sort);

        Pageable pageable = PageRequest.of(page, size, parseSort(sort));
        Page<CardEntity> p = cards.search(
                filter.getOwnerId(),
                filter.getStatus(),
                filter.getQ(),
                pageable
        );

        log.debug("Найдено {} карт", p.getTotalElements());
        return p.map(CardMapper::toDto);
    }

    @Override
    public CardDTO updateStatus(UUID cardId, CardStatus status) {
        log.info("Обновление статуса карты id={} -> {}", cardId, status);
        CardEntity entity = getEntity(cardId);

        if (status == CardStatus.EXPIRED) {
            log.warn("Попытка вручную выставить статус EXPIRED для карты {}", cardId);
            throw new ValidationException("EXPIRED is system-managed");
        }
        if (isExpired(entity.getExpiryDate())) {
            log.warn("Попытка изменить статус просроченной карты {}", cardId);
            throw new ValidationException("Card is expired; status change not allowed");
        }

        entity.setStatus(status);
        log.info("Статус карты {} успешно изменён на {}", cardId, status);
        return CardMapper.toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public CardEntity getEntity(UUID cardId) {
        return cards.findById(cardId)
                .orElseThrow(() -> {
                    log.error("Карта не найдена: {}", cardId);
                    return new NotFoundException("Card not found: " + cardId);
                });
    }

    // ==== private helpers ====

    private Sort parseSort(String sort) {
        if (sort == null || sort.isBlank()) return Sort.by("id").descending();
        String[] p = sort.split(",", 2);
        boolean desc = p.length == 2 && p[1].equalsIgnoreCase("desc");
        return desc ? Sort.by(p[0]).descending() : Sort.by(p[0]).ascending();
    }

    private static String normalize(String pan) {
        return pan == null ? "" : pan.replaceAll("\\s", "");
    }

    private static boolean isExpired(LocalDate date) {
        return date.isBefore(LocalDate.now());
    }

    private static boolean luhnValid(String digits) {
        int sum = 0;
        boolean alt = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int n = digits.charAt(i) - '0';
            if (alt) {
                n *= 2;
                if (n > 9) n -= 9;
            }
            sum += n;
            alt = !alt;
        }
        return sum % 10 == 0;
    }
}