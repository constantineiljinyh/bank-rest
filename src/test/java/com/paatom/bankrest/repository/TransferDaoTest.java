package com.paatom.bankrest.repository;

import com.paatom.bankrest.config.QuerydslConfig;
import com.paatom.bankrest.entity.CardEntity;
import com.paatom.bankrest.entity.TransferEntity;
import com.paatom.bankrest.entity.UserEntity;
import com.paatom.bankrest.enums.CardStatus;
import com.paatom.bankrest.enums.Role;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.*;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({TransferDao.class, QuerydslConfig.class})
@ActiveProfiles("test")
class TransferDaoTest {

    @Autowired EntityManager em;
    @Autowired TransferDao transferDao;

    private UserEntity alice;
    private UserEntity bob;

    private CardEntity a1;
    private CardEntity a2;
    private CardEntity b1;

    private TransferEntity t1_a1_to_b1_10;
    private TransferEntity t2_b1_to_a1_30;
    private TransferEntity t3_a2_to_a1_20;
    private TransferEntity t4_b1_to_b1_40;

    @BeforeEach
    void setUp() {
        alice = UserEntity.builder()
                .username("alice").password("x").role(Role.USER).build();
        bob = UserEntity.builder()
                .username("bob").password("x").role(Role.USER).build();
        em.persist(alice);
        em.persist(bob);

        // --- карты ---
        a1 = CardEntity.builder()
                .encryptedNumber("enc-a1").maskedNumber("4111 **** **** 1111")
                .owner(alice).expiryDate(LocalDate.now().plusYears(3))
                .status(CardStatus.ACTIVE).balance(new BigDecimal("100.00"))
                .build();
        em.persist(a1);

        a2 = CardEntity.builder()
                .encryptedNumber("enc-a2").maskedNumber("4222 **** **** 2222")
                .owner(alice).expiryDate(LocalDate.now().plusYears(2))
                .status(CardStatus.ACTIVE).balance(new BigDecimal("50.00"))
                .build();
        em.persist(a2);

        b1 = CardEntity.builder()
                .encryptedNumber("enc-b1").maskedNumber("4333 **** **** 3333")
                .owner(bob).expiryDate(LocalDate.now().plusYears(1))
                .status(CardStatus.ACTIVE).balance(new BigDecimal("77.77"))
                .build();
        em.persist(b1);

        t1_a1_to_b1_10 = TransferEntity.builder()
                .fromCard(a1).toCard(b1).amount(new BigDecimal("10.00"))
                .build();
        em.persist(t1_a1_to_b1_10);

        t2_b1_to_a1_30 = TransferEntity.builder()
                .fromCard(b1).toCard(a1).amount(new BigDecimal("30.00"))
                .build();
        em.persist(t2_b1_to_a1_30);

        t3_a2_to_a1_20 = TransferEntity.builder()
                .fromCard(a2).toCard(a1).amount(new BigDecimal("20.00"))
                .build();
        em.persist(t3_a2_to_a1_20);

        t4_b1_to_b1_40 = TransferEntity.builder()
                .fromCard(b1).toCard(b1).amount(new BigDecimal("40.00"))
                .build();
        em.persist(t4_b1_to_b1_40);

        em.flush();
        em.clear();
    }

    @Test
    @DisplayName("historyForCard: по карте возвращаются входящие и исходящие; сортировка по amount desc")
    void historyForCard_sortsAndFilters_ok() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Order.desc("amount")));
        Page<TransferEntity> page = transferDao.historyForCard(a1.getId(), pageable);

        assertThat(page.getTotalElements()).isEqualTo(3); // t1, t2, t3 — все затрагивают a1
        assertThat(page.getContent()).extracting(TransferEntity::getAmount)
                .containsExactly(new BigDecimal("30.00"), new BigDecimal("20.00"), new BigDecimal("10.00"));
    }

    @Test
    @DisplayName("historyForCard: пагинация работает")
    void historyForCard_pagination_ok() {
        Pageable pageable = PageRequest.of(0, 2, Sort.by(Sort.Order.desc("amount")));
        Page<TransferEntity> page = transferDao.historyForCard(a1.getId(), pageable);

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getContent()).extracting(TransferEntity::getAmount)
                .containsExactly(new BigDecimal("30.00"), new BigDecimal("20.00"));

        Pageable next = page.nextPageable();
        Page<TransferEntity> page2 = transferDao.historyForCard(a1.getId(), next);
        assertThat(page2.getContent()).extracting(TransferEntity::getAmount)
                .containsExactly(new BigDecimal("10.00"));
    }

    @Test
    @DisplayName("historyForCard: пустой результат, если по карте нет переводов")
    void historyForCard_empty_ok() {
        CardEntity lonely = CardEntity.builder()
                .encryptedNumber("enc-lonely").maskedNumber("4999 **** **** 9999")
                .owner(alice).expiryDate(LocalDate.now().plusYears(5))
                .status(CardStatus.ACTIVE).balance(new BigDecimal("9.99"))
                .build();
        em.persist(lonely);
        em.flush();
        em.clear();

        Page<TransferEntity> page = transferDao.historyForCard(lonely.getId(),
                PageRequest.of(0, 10, Sort.by("amount")));
        assertThat(page.getTotalElements()).isEqualTo(0);
        assertThat(page.getContent()).isEmpty();
    }

    @Test
    @DisplayName("historyForUser: по пользователю — все переводы, где участвуют его карты; сортировка по amount asc")
    void historyForUser_filtersAndSorts_ok() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Order.asc("amount")));
        Page<TransferEntity> page = transferDao.historyForUser(alice.getId(), pageable);

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).extracting(TransferEntity::getAmount)
                .containsExactly(new BigDecimal("10.00"), new BigDecimal("20.00"), new BigDecimal("30.00"));

        assertThat(page.getContent()).noneMatch(t -> t.getId().equals(t4_b1_to_b1_40.getId()));
    }

    @Test
    @DisplayName("historyForUser: пагинация работает")
    void historyForUser_pagination_ok() {
        Pageable pageable = PageRequest.of(0, 2, Sort.by(Sort.Order.asc("amount")));
        Page<TransferEntity> page = transferDao.historyForUser(alice.getId(), pageable);

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getContent()).extracting(TransferEntity::getAmount)
                .containsExactly(new BigDecimal("10.00"), new BigDecimal("20.00"));

        Pageable next = page.nextPageable();
        Page<TransferEntity> page2 = transferDao.historyForUser(alice.getId(), next);
        assertThat(page2.getContent()).extracting(TransferEntity::getAmount)
                .containsExactly(new BigDecimal("30.00"));
    }

    @Test
    @DisplayName("CRUD: save / findById / existsById / deleteById для TransferDao")
    void basicCrud_ok() {
        TransferEntity tmp = TransferEntity.builder()
                .fromCard(a1).toCard(a2).amount(new BigDecimal("5.55"))
                .build();

        TransferEntity saved = transferDao.save(tmp);
        UUID id = saved.getId();

        assertThat(id).isNotNull();
        assertThat(transferDao.existsById(id)).isTrue();

        var found = transferDao.findById(id);
        assertThat(found).isPresent();
        assertThat(found.get().getAmount()).isEqualByComparingTo("5.55");

        transferDao.deleteById(id);
        assertThat(transferDao.findById(id)).isEmpty();
        assertThat(transferDao.existsById(id)).isFalse();
    }
}