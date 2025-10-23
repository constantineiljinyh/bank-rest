package com.paatom.bankrest.service;

import com.paatom.bankrest.dto.CardDTO;
import com.paatom.bankrest.dto.CardFilter;
import com.paatom.bankrest.dto.CreateCardRequest;
import com.paatom.bankrest.entity.CardEntity;
import com.paatom.bankrest.entity.UserEntity;
import com.paatom.bankrest.enums.CardStatus;
import com.paatom.bankrest.exception.NotFoundException;
import com.paatom.bankrest.exception.ValidationException;
import com.paatom.bankrest.repository.CardDao;
import com.paatom.bankrest.repository.UserDao;
import com.paatom.bankrest.util.CardNumberUtils;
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

class CardServiceImplTest {

    @Mock
    private CardDao cardDao;

    @Mock
    private UserDao userDao;

    @Mock
    private CardCryptoService crypto;

    @InjectMocks
    private CardServiceImpl service;

    @Captor
    private ArgumentCaptor<CardEntity> entityCaptor;

    @Captor
    private ArgumentCaptor<Pageable> pageableCaptor;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    // ---------- create ----------

    @Test
    void create_shouldSucceed_whenValid() {
        UUID ownerId = UUID.randomUUID();
        UserEntity owner = new UserEntity();
        owner.setId(ownerId);

        String rawPan = "4111 1111 1111 1111"; // валидный Luhn + 16 цифр
        String normalized = rawPan.replaceAll("\\s", "");
        String encrypted = "enc:" + normalized;

        when(userDao.findById(ownerId)).thenReturn(Optional.of(owner));
        when(crypto.encrypt(normalized)).thenReturn(encrypted);

        // имитируем сохранение: присвоим id
        UUID cardId = UUID.randomUUID();
        when(cardDao.save(any(CardEntity.class))).thenAnswer(inv -> {
            CardEntity e = inv.getArgument(0);
            e.setId(cardId);
            return e;
        });

        CreateCardRequest req = CreateCardRequest.builder()
                .ownerId(ownerId)
                .cardNumber(rawPan)
                .expiryDate(LocalDate.now().plusYears(3))
                .initialBalance(new BigDecimal("123.456")) // проверим setScale(2)
                .build();

        CardDTO dto = service.create(req);

        verify(cardDao).save(entityCaptor.capture());
        CardEntity saved = entityCaptor.getValue();

        assertThat(saved.getOwner()).isEqualTo(owner);
        assertThat(saved.getEncryptedNumber()).isEqualTo(encrypted);
        assertThat(saved.getMaskedNumber()).isEqualTo(CardNumberUtils.mask(normalized));
        assertThat(saved.getBalance()).isEqualByComparingTo(new BigDecimal("123.46"));
        assertThat(saved.getStatus()).isEqualTo(CardStatus.ACTIVE);
        assertThat(saved.getExpiryDate()).isEqualTo(req.getExpiryDate());

        assertThat(dto).isNotNull();
        assertThat(dto.getId()).isEqualTo(cardId);
        assertThat(dto.getMaskedNumber()).isEqualTo(saved.getMaskedNumber());
        assertThat(dto.getStatus()).isEqualTo(CardStatus.ACTIVE);
    }

    @Test
    void create_shouldThrow_whenOwnerNotFound() {
        UUID ownerId = UUID.randomUUID();
        when(userDao.findById(ownerId)).thenReturn(Optional.empty());

        CreateCardRequest req = CreateCardRequest.builder()
                .ownerId(ownerId)
                .cardNumber("4111111111111111")
                .expiryDate(LocalDate.now().plusYears(1))
                .build();

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Owner not found");
        verify(cardDao, never()).save(any());
    }

    @Test
    void create_shouldThrow_whenPanNot16Digits() {
        UUID ownerId = UUID.randomUUID();
        when(userDao.findById(ownerId)).thenReturn(Optional.of(new UserEntity()));

        CreateCardRequest req = CreateCardRequest.builder()
                .ownerId(ownerId)
                .cardNumber("123456789012345") // 15 цифр
                .expiryDate(LocalDate.now().plusYears(1))
                .build();

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("16 digits");
    }

    @Test
    void create_shouldThrow_whenLuhnFails() {
        UUID ownerId = UUID.randomUUID();
        when(userDao.findById(ownerId)).thenReturn(Optional.of(new UserEntity()));

        // 16 цифр, но Luhn не пройдёт
        CreateCardRequest req = CreateCardRequest.builder()
                .ownerId(ownerId)
                .cardNumber("4000000000000000")
                .expiryDate(LocalDate.now().plusYears(1))
                .build();

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Luhn");
    }

    @Test
    void create_shouldThrow_whenExpiryNull() {
        UUID ownerId = UUID.randomUUID();
        when(userDao.findById(ownerId)).thenReturn(Optional.of(new UserEntity()));

        CreateCardRequest req = CreateCardRequest.builder()
                .ownerId(ownerId)
                .cardNumber("4111111111111111")
                .expiryDate(null)
                .build();

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("expiry");
    }

    @Test
    void create_shouldThrow_whenExpiredAlready() {
        UUID ownerId = UUID.randomUUID();
        when(userDao.findById(ownerId)).thenReturn(Optional.of(new UserEntity()));

        CreateCardRequest req = CreateCardRequest.builder()
                .ownerId(ownerId)
                .cardNumber("4111111111111111")
                .expiryDate(LocalDate.now().minusDays(1))
                .build();

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("expired");
    }

    // ---------- delete ----------

    @Test
    void delete_shouldThrow_whenNotFound() {
        UUID id = UUID.randomUUID();
        when(cardDao.existsById(id)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(id))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Card not found");
        verify(cardDao, never()).deleteById(any());
    }

    @Test
    void delete_shouldDelete_whenExists() {
        UUID id = UUID.randomUUID();
        when(cardDao.existsById(id)).thenReturn(true);

        service.delete(id);

        verify(cardDao).deleteById(id);
    }

    // ---------- get ----------

    @Test
    void get_shouldReturnDto_whenFound() {
        UUID id = UUID.randomUUID();
        CardEntity e = CardEntity.builder()
                .id(id)
                .maskedNumber("**** **** **** 1111")
                .status(CardStatus.ACTIVE)
                .balance(new BigDecimal("10.00"))
                .expiryDate(LocalDate.now().plusYears(1))
                .build();
        when(cardDao.findById(id)).thenReturn(Optional.of(e));

        CardDTO dto = service.get(id);

        assertThat(dto).isNotNull();
        assertThat(dto.getId()).isEqualTo(id);
        assertThat(dto.getMaskedNumber()).isEqualTo("**** **** **** 1111");
        assertThat(dto.getStatus()).isEqualTo(CardStatus.ACTIVE);
    }

    @Test
    void get_shouldThrow_whenNotFound() {
        UUID id = UUID.randomUUID();
        when(cardDao.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Card not found");
    }

    // ---------- find (search + сортировка/пагинация) ----------

    @Test
    void find_shouldPassFilterAndPaginate_andMap() {
        CardFilter filter = CardFilter.builder()
                .ownerId(UUID.randomUUID())
                .status(CardStatus.ACTIVE)
                .q("1111")
                .build();

        CardEntity e1 = CardEntity.builder().id(UUID.randomUUID()).maskedNumber("**** **** **** 1111").status(CardStatus.ACTIVE).build();
        Page<CardEntity> page = new PageImpl<>(List.of(e1), PageRequest.of(0, 5), 1);

        when(cardDao.search(eq(filter.getOwnerId()), eq(filter.getStatus()), eq(filter.getQ()), any(Pageable.class)))
                .thenReturn(page);

        Page<CardDTO> result = service.find(filter, 0, 5, "createdAt,desc");

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(e1.getId());
    }

    @Test
    void find_shouldApplyDefaultSort_whenSortBlank() {
        CardFilter filter = CardFilter.builder().build();
        when(cardDao.search(any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(1, 10, Sort.by("id").descending()), 0));

        service.find(filter, 1, 10, "  "); // пустая сортировка

        verify(cardDao).search(any(), any(), any(), pageableCaptor.capture());
        Pageable used = pageableCaptor.getValue();
        // Дефолт — Sort.by("id").descending()
        Sort.Order order = used.getSort().getOrderFor("id");
        assertThat(order).isNotNull();
        assertThat(order.getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void find_shouldParseSort_ascending() {
        CardFilter filter = CardFilter.builder().build();
        when(cardDao.search(any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20, Sort.by("expiryDate").ascending()), 0));

        service.find(filter, 0, 20, "expiryDate,asc");

        verify(cardDao).search(any(), any(), any(), pageableCaptor.capture());
        Pageable used = pageableCaptor.getValue();
        Sort.Order order = used.getSort().getOrderFor("expiryDate");
        assertThat(order).isNotNull();
        assertThat(order.getDirection()).isEqualTo(Sort.Direction.ASC);
    }

    // ---------- updateStatus ----------

    @Test
    void updateStatus_shouldThrow_whenStatusExpiredRequested() {
        UUID id = UUID.randomUUID();
        CardEntity e = CardEntity.builder()
                .id(id)
                .status(CardStatus.ACTIVE)
                .expiryDate(LocalDate.now().plusYears(1))
                .build();
        when(cardDao.findById(id)).thenReturn(Optional.of(e));

        assertThatThrownBy(() -> service.updateStatus(id, CardStatus.EXPIRED))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("system-managed");
    }

    @Test
    void updateStatus_shouldThrow_whenCardAlreadyExpired() {
        UUID id = UUID.randomUUID();
        CardEntity e = CardEntity.builder()
                .id(id)
                .status(CardStatus.ACTIVE)
                .expiryDate(LocalDate.now().minusDays(1))
                .build();
        when(cardDao.findById(id)).thenReturn(Optional.of(e));

        assertThatThrownBy(() -> service.updateStatus(id, CardStatus.BLOCKED))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void updateStatus_shouldUpdate_whenValid() {
        UUID id = UUID.randomUUID();
        CardEntity e = CardEntity.builder()
                .id(id)
                .status(CardStatus.ACTIVE)
                .expiryDate(LocalDate.now().plusYears(1))
                .build();
        when(cardDao.findById(id)).thenReturn(Optional.of(e));

        CardDTO dto = service.updateStatus(id, CardStatus.BLOCKED);

        assertThat(e.getStatus()).isEqualTo(CardStatus.BLOCKED); // состояние изменено на сущности
        assertThat(dto.getStatus()).isEqualTo(CardStatus.BLOCKED); // и в маппере
    }

    // ---------- getEntity (публичный метод интерфейса) ----------

    @Test
    void getEntity_shouldReturn_whenExists() {
        UUID id = UUID.randomUUID();
        CardEntity e = CardEntity.builder().id(id).build();
        when(cardDao.findById(id)).thenReturn(Optional.of(e));

        CardEntity out = service.getEntity(id);
        assertThat(out).isSameAs(e);
    }

    @Test
    void getEntity_shouldThrow_whenMissing() {
        UUID id = UUID.randomUUID();
        when(cardDao.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getEntity(id))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Card not found");
    }
}