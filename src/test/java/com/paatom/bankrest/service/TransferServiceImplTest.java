package com.paatom.bankrest.service;

import com.paatom.bankrest.dto.TransferDTO;
import com.paatom.bankrest.dto.TransferRequest;
import com.paatom.bankrest.entity.CardEntity;
import com.paatom.bankrest.entity.TransferEntity;
import com.paatom.bankrest.entity.UserEntity;
import com.paatom.bankrest.enums.CardStatus;
import com.paatom.bankrest.repository.CardDao;
import com.paatom.bankrest.repository.TransferDao;
import com.paatom.bankrest.repository.UserDao;
import com.paatom.bankrest.exception.ForbiddenException;
import com.paatom.bankrest.exception.NotFoundException;
import com.paatom.bankrest.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;
import org.springframework.data.domain.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TransferServiceImplTest {

    @Mock
    private TransferDao transferDao;

    @Mock
    private CardDao cardDao;

    @Mock
    private UserDao userDao;

    @InjectMocks
    private TransferServiceImpl service;

    @BeforeEach
    void init() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void transfer_shouldThrow_whenSelfTransfer() {
        UUID cardId = UUID.randomUUID();
        TransferRequest req = TransferRequest.builder()
                .fromCardId(cardId)
                .toCardId(cardId)
                .amount(BigDecimal.TEN)
                .build();

        assertThatThrownBy(() -> service.transfer("alice", req))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void transfer_shouldThrow_whenUserNotFound() {
        TransferRequest req = TransferRequest.builder()
                .fromCardId(UUID.randomUUID())
                .toCardId(UUID.randomUUID())
                .amount(BigDecimal.TEN)
                .build();

        when(userDao.findByUsername("bob")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.transfer("bob", req))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void transfer_shouldThrow_whenCardNotOwned() {
        // user
        UUID userId = UUID.randomUUID();
        UserEntity user = new UserEntity();
        user.setId(userId);
        when(userDao.findByUsername("alice")).thenReturn(Optional.of(user));

        // cards
        UUID fromId = UUID.randomUUID();
        UUID toId = UUID.randomUUID();

        CardEntity from = CardEntity.builder()
                .id(fromId)
                .owner(user) // принадлежит alice
                .balance(BigDecimal.valueOf(5))
                .status(CardStatus.ACTIVE)
                .expiryDate(LocalDate.now().plusYears(1))
                .build();

        // чужой владелец
        UserEntity other = new UserEntity();
        other.setId(UUID.randomUUID());

        CardEntity to = CardEntity.builder()
                .id(toId)
                .owner(other) // НЕ принадлежит alice
                .balance(BigDecimal.ZERO)
                .status(CardStatus.ACTIVE)
                .expiryDate(LocalDate.now().plusYears(1))
                .build();

        // Сервис запрашивает обе карты одним вызовом:
        when(cardDao.findAllByIdForUpdate(anyList()))
                .thenReturn(List.of(from, to));

        TransferRequest req = TransferRequest.builder()
                .fromCardId(fromId)
                .toCardId(toId)
                .amount(BigDecimal.TEN)
                .build();

        assertThatThrownBy(() -> service.transfer("alice", req))
                .isInstanceOf(ForbiddenException.class);
    }



    @Test
    void transfer_shouldThrow_whenInsufficientFunds() {
        // user
        UUID userId = UUID.randomUUID();
        UserEntity user = new UserEntity();
        user.setId(userId);
        when(userDao.findByUsername("alice")).thenReturn(Optional.of(user));

        // cards (обе принадлежат пользователю)
        UUID fromId = UUID.randomUUID();
        UUID toId = UUID.randomUUID();

        CardEntity from = CardEntity.builder()
                .id(fromId)
                .owner(user)
                .balance(BigDecimal.valueOf(5))
                .status(CardStatus.ACTIVE)
                .expiryDate(LocalDate.now().plusYears(1))
                .build();

        CardEntity to = CardEntity.builder()
                .id(toId)
                .owner(user)
                .balance(BigDecimal.ZERO)
                .status(CardStatus.ACTIVE)
                .expiryDate(LocalDate.now().plusYears(1))
                .build();

        when(cardDao.findAllByIdForUpdate(anyList()))
                .thenReturn(List.of(from, to));

        TransferRequest req = TransferRequest.builder()
                .fromCardId(fromId)
                .toCardId(toId)
                .amount(BigDecimal.valueOf(10))
                .build();

        assertThatThrownBy(() -> service.transfer("alice", req))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Insufficient funds");
    }

    @Test
    void transfer_shouldSucceed_whenOk() {
        // user
        UUID userId = UUID.randomUUID();
        UserEntity user = new UserEntity();
        user.setId(userId);
        when(userDao.findByUsername("carol")).thenReturn(Optional.of(user));

        // cards
        UUID fromId = UUID.randomUUID();
        UUID toId = UUID.randomUUID();

        CardEntity from = CardEntity.builder()
                .id(fromId)
                .owner(user)
                .balance(BigDecimal.valueOf(100).setScale(2))
                .status(CardStatus.ACTIVE)
                .expiryDate(LocalDate.now().plusYears(1))
                .build();

        CardEntity to = CardEntity.builder()
                .id(toId)
                .owner(user)
                .balance(BigDecimal.valueOf(10).setScale(2))
                .status(CardStatus.ACTIVE)
                .expiryDate(LocalDate.now().plusYears(1))
                .build();

        when(cardDao.findAllByIdForUpdate(anyList()))
                .thenReturn(List.of(from, to));

        // persist transfer entity
        TransferEntity saved = TransferEntity.builder()
                .id(UUID.randomUUID())
                .fromCard(from)
                .toCard(to)
                .amount(BigDecimal.valueOf(25).setScale(2))
                .build();
        when(transferDao.save(any(TransferEntity.class))).thenReturn(saved);

        TransferRequest req = TransferRequest.builder()
                .fromCardId(fromId)
                .toCardId(toId)
                .amount(BigDecimal.valueOf(25))
                .build();

        TransferDTO dto = service.transfer("carol", req);

        assertThat(from.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(75).setScale(2));
        assertThat(to.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(35).setScale(2));
        assertThat(dto).isNotNull();
        verify(transferDao).save(any(TransferEntity.class));
    }

    @Test
    void historyForUser_shouldReturnPage() {
        // user
        UUID userId = UUID.randomUUID();
        UserEntity user = new UserEntity();
        user.setId(userId);
        when(userDao.findByUsername("dave")).thenReturn(Optional.of(user));

        // важно: сервис передаёт PageRequest с Sort, поэтому матчим по типу
        when(transferDao.historyForUser(eq(userId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10, Sort.by("createdAt").descending()), 0));

        Page<TransferDTO> page = service.historyForUser("dave", 0, 10);
        assertThat(page.getTotalElements()).isEqualTo(0);
        assertThat(page.getContent()).isEmpty();
    }

    @Test
    void historyForCard_shouldReturnPage() {
        // user
        UUID userId = UUID.randomUUID();
        UserEntity user = new UserEntity();
        user.setId(userId);
        when(userDao.findByUsername("dave")).thenReturn(Optional.of(user));

        // карта принадлежит пользователю (проверка владения пройдёт)
        UUID cardId = UUID.randomUUID();
        when(cardDao.findByIdAndOwner(cardId, userId))
                .thenReturn(Optional.of(CardEntity.builder().id(cardId).owner(user).build()));

        when(transferDao.historyForCard(eq(cardId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10, Sort.by("createdAt").descending()), 0));

        Page<TransferDTO> page = service.historyForCard(cardId, 0, 10, "dave");
        assertThat(page.getTotalElements()).isEqualTo(0);
        assertThat(page.getContent()).isEmpty();
    }
}