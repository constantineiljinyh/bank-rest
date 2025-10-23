package com.paatom.bankrest.service;

import com.paatom.bankrest.dto.TransferDTO;
import com.paatom.bankrest.dto.TransferRequest;
import com.paatom.bankrest.entity.CardEntity;
import com.paatom.bankrest.entity.UserEntity;
import com.paatom.bankrest.enums.CardStatus;
import com.paatom.bankrest.exception.ForbiddenException;
import com.paatom.bankrest.exception.NotFoundException;
import com.paatom.bankrest.exception.ValidationException;
import com.paatom.bankrest.mapper.TransferMapper;
import com.paatom.bankrest.repository.CardDao;
import com.paatom.bankrest.repository.TransferDao;
import com.paatom.bankrest.repository.UserDao;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransferServiceImpl implements TransferService {

    private final TransferDao transfers;
    private final CardDao cards;
    private final UserDao users;

    @Override
    @Transactional
    public TransferDTO transfer(String username, TransferRequest req) {
        log.info("Запрос перевода от пользователя='{}': fromCard={}, toCard={}, amount={}",
                username, req.getFromCardId(), req.getToCardId(), req.getAmount());

        if (req.isSelfTransfer()) {
            log.warn("Самоперевод запрещён: fromCard == toCard ({})", req.getFromCardId());
            throw new ValidationException("Self transfer is not allowed");
        }

        UserEntity user = users.findByUsername(username)
                .orElseThrow(() -> {
                    log.error("Пользователь не найден: {}", username);
                    return new NotFoundException("User not found: " + username);
                });

        // Блокируем обе карты в стабильном порядке
        List<UUID> ordered = Stream.of(req.getFromCardId(), req.getToCardId())
                .sorted()
                .collect(Collectors.toList());
        log.debug("Блокировка карт по порядку: {}", ordered);
        List<CardEntity> locked = cards.findAllByIdForUpdate(ordered);

        CardEntity from = locked.stream()
                .filter(c -> c.getId().equals(req.getFromCardId()))
                .findFirst()
                .orElseThrow(() -> {
                    log.error("Карта-источник не найдена: {}", req.getFromCardId());
                    return new NotFoundException("From-card not found");
                });

        CardEntity to = locked.stream()
                .filter(c -> c.getId().equals(req.getToCardId()))
                .findFirst()
                .orElseThrow(() -> {
                    log.error("Карта-получатель не найдена: {}", req.getToCardId());
                    return new NotFoundException("To-card not found");
                });

        if (!from.getOwner().getId().equals(user.getId())) {
            log.warn("Попытка перевода с чужой карты. user={}, from.owner={}", user.getId(), from.getOwner().getId());
            throw new ForbiddenException("From-card not owned by user");
        }
        if (!to.getOwner().getId().equals(user.getId())) {
            log.warn("Попытка перевода на чужую карту. user={}, to.owner={}", user.getId(), to.getOwner().getId());
            throw new ForbiddenException("To-card not owned by user");
        }

        validateActive(from, to);

        if (from.getBalance().compareTo(req.getAmount()) < 0) {
            log.warn("Недостаточно средств: fromCard={}, balance={}, amount={}",
                    from.getId(), from.getBalance(), req.getAmount());
            throw new ValidationException("Insufficient funds");
        }

        BigDecimal amt = req.getAmount().setScale(2);
        from.setBalance(from.getBalance().subtract(amt));
        to.setBalance(to.getBalance().add(amt));

        var t = com.paatom.bankrest.entity.TransferEntity.builder()
                .fromCard(from)
                .toCard(to)
                .amount(amt)
                .build();

        com.paatom.bankrest.entity.TransferEntity saved = transfers.save(t);
        log.info("Перевод выполнен: id={}, from={}, to={}, amount={}",
                saved.getId(), from.getId(), to.getId(), amt);

        return TransferMapper.toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TransferDTO> historyForUser(String username, int page, int size) {
        log.debug("История переводов для пользователя='{}', page={}, size={}", username, page, size);

        UserEntity user = users.findByUsername(username)
                .orElseThrow(() -> {
                    log.error("Пользователь не найден: {}", username);
                    return new NotFoundException("User not found: " + username);
                });

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<com.paatom.bankrest.entity.TransferEntity> p = transfers.historyForUser(user.getId(), pageable);

        log.debug("Найдено операций: {}", p.getTotalElements());
        return p.map(TransferMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TransferDTO> historyForCard(UUID cardId, int page, int size, String username) {
        log.debug("История переводов по карте={} для пользователя='{}', page={}, size={}",
                cardId, username, page, size);

        UserEntity user = users.findByUsername(username)
                .orElseThrow(() -> {
                    log.error("Пользователь не найден: {}", username);
                    return new NotFoundException("User not found: " + username);
                });

        cards.findByIdAndOwner(cardId, user.getId())
                .orElseThrow(() -> {
                    log.warn("Попытка доступа к чужой карте. user={}, card={}", user.getId(), cardId);
                    return new ForbiddenException("Card not owned by user");
                });

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<com.paatom.bankrest.entity.TransferEntity> p = transfers.historyForCard(cardId, pageable);

        log.debug("Найдено операций по карте {}: {}", cardId, p.getTotalElements());
        return p.map(TransferMapper::toDto);
    }

    private void validateActive(CardEntity from, CardEntity to) {
        if (from.getStatus() != CardStatus.ACTIVE || to.getStatus() != CardStatus.ACTIVE) {
            log.warn("Статусы карт не ACTIVE: from.status={}, to.status={}", from.getStatus(), to.getStatus());
            throw new ValidationException("Both cards must be ACTIVE");
        }

        LocalDate today = LocalDate.now();
        if (from.getExpiryDate() != null && from.getExpiryDate().isBefore(today)) {
            log.warn("Карта-источник просрочена: {} (expiry={})", from.getId(), from.getExpiryDate());
            throw new ValidationException("From-card is expired");
        }
        if (to.getExpiryDate() != null && to.getExpiryDate().isBefore(today)) {
            log.warn("Карта-получатель просрочена: {} (expiry={})", to.getId(), to.getExpiryDate());
            throw new ValidationException("To-card is expired");
        }
    }
}