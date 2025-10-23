package com.paatom.bankrest.repository;

import com.paatom.bankrest.entity.CardEntity;
import com.paatom.bankrest.entity.QCardEntity;
import com.paatom.bankrest.enums.CardStatus;
import com.paatom.bankrest.util.QuerydslSortUtil;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.OrderSpecifier;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class CardDao extends AbstractDao<CardEntity, UUID> {

    public CardDao(jakarta.persistence.EntityManager em) {
        super(CardEntity.class, em);
    }

    /**
     * Поиск/фильтрация + пагинация (по maskedNumber).
     */
    public Page<CardEntity> search(UUID ownerId,
                                   CardStatus status,
                                   String query,
                                   Pageable pageable) {
        QCardEntity c = QCardEntity.cardEntity;

        BooleanBuilder where = new BooleanBuilder();
        if (ownerId != null) {
            where.and(c.owner.id.eq(ownerId));
        }
        if (status != null) {
            where.and(c.status.eq(status));
        }
        if (query != null && !query.isBlank()) {
            where.and(c.maskedNumber.containsIgnoreCase(query.trim()));
        }

        Long total = query()
                .select(c.count())
                .from(c)
                .where(where)
                .fetchFirst();
        long totalCount = total == null ? 0L : total;

        OrderSpecifier<?>[] order = QuerydslSortUtil
                .toOrderSpecifiers(pageable.getSort(), CardEntity.class, c.getMetadata().getName());

        List<CardEntity> content = query()
                .selectFrom(c)
                .where(where)
                .orderBy(order)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        return new PageImpl<>(content, pageable, totalCount);
    }

    /**
     * Карта по id, но только если принадлежит ownerId.
     */
    public Optional<CardEntity> findByIdAndOwner(UUID cardId, UUID ownerId) {
        QCardEntity c = QCardEntity.cardEntity;
        CardEntity entity = query()
                .selectFrom(c)
                .where(c.id.eq(cardId).and(c.owner.id.eq(ownerId)))
                .fetchOne();
        return Optional.ofNullable(entity);
    }

    /**
     * Пессимистическая блокировка списка карт.
     */
    public List<CardEntity> findAllByIdForUpdate(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }

        return this.em.createQuery(
                        "select c from CardEntity c where c.id in :ids", CardEntity.class)
                .setParameter("ids", ids)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
    }
}