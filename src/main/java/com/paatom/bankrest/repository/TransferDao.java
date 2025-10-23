package com.paatom.bankrest.repository;

import com.paatom.bankrest.entity.QCardEntity;
import com.paatom.bankrest.entity.QTransferEntity;
import com.paatom.bankrest.entity.TransferEntity;
import com.paatom.bankrest.util.QuerydslSortUtil;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.OrderSpecifier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class TransferDao extends AbstractDao<TransferEntity, UUID> {

    public TransferDao(jakarta.persistence.EntityManager em) {
        super(TransferEntity.class, em);
    }

    /**
     * История по конкретной карте (входящие/исходящие).
     */
    public Page<TransferEntity> historyForCard(UUID cardId, Pageable pageable) {
        QTransferEntity t = QTransferEntity.transferEntity;

        BooleanBuilder cond = new BooleanBuilder()
                .and(t.fromCard.id.eq(cardId).or(t.toCard.id.eq(cardId)));

        Long total = query()
                .select(t.count())
                .from(t)
                .where(cond)
                .fetchFirst();
        long totalCount = total == null ? 0L : total;

        OrderSpecifier<?>[] order = QuerydslSortUtil
                .toOrderSpecifiers(pageable.getSort(), TransferEntity.class, t.getMetadata().getName());

        List<TransferEntity> content = query()
                .selectFrom(t)
                .where(cond)
                .orderBy(order)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        return new PageImpl<>(content, pageable, totalCount);
    }

    /**
     * История по пользователю: все переводы, где участвуют его карты.
     */
    public Page<TransferEntity> historyForUser(UUID userId, Pageable pageable) {
        QTransferEntity t = QTransferEntity.transferEntity;
        QCardEntity from = QCardEntity.cardEntity;
        QCardEntity to = new QCardEntity("toCard");

        BooleanBuilder cond = new BooleanBuilder()
                .and(from.owner.id.eq(userId).or(to.owner.id.eq(userId)));

        Long total = query()
                .select(t.count())
                .from(t)
                .leftJoin(t.fromCard, from)
                .leftJoin(t.toCard, to)
                .where(cond)
                .fetchFirst();
        long totalCount = total == null ? 0L : total;

        OrderSpecifier<?>[] order = QuerydslSortUtil
                .toOrderSpecifiers(pageable.getSort(), TransferEntity.class, t.getMetadata().getName());

        List<TransferEntity> content = query()
                .selectFrom(t)
                .leftJoin(t.fromCard, from).fetchJoin()
                .leftJoin(t.toCard, to).fetchJoin()
                .where(cond)
                .orderBy(order)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        return new PageImpl<>(content, pageable, totalCount);
    }
}