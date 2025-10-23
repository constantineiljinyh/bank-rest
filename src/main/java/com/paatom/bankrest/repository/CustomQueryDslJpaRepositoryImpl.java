package com.paatom.bankrest.repository;

import com.querydsl.core.dml.DeleteClause;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.FactoryExpression;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.dsl.PathBuilder;
import com.querydsl.jpa.JPQLQuery;
import com.querydsl.jpa.JPQLQueryFactory;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.support.JpaEntityInformation;
import org.springframework.data.jpa.repository.support.Querydsl;
import org.springframework.data.jpa.repository.support.QuerydslJpaRepository;
import org.springframework.data.querydsl.EntityPathResolver;
import org.springframework.data.querydsl.SimpleEntityPathResolver;
import org.springframework.transaction.annotation.Transactional;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

public abstract class CustomQueryDslJpaRepositoryImpl<T, ID extends Serializable> extends QuerydslJpaRepository<T, ID> implements CustomQueryDslJpaRepository<T, ID> {
    private static final EntityPathResolver DEFAULT_ENTITY_PATH_RESOLVER;
    private final EntityPath<T> path;
    private final PathBuilder<T> builder;
    private final Querydsl querydsl;
    protected final EntityManager em;
    @Autowired
    private JPQLQueryFactory query;

    public CustomQueryDslJpaRepositoryImpl(JpaEntityInformation<T, ID> entityInfo, EntityManager em) {
        this(entityInfo, em, DEFAULT_ENTITY_PATH_RESOLVER);
    }

    public CustomQueryDslJpaRepositoryImpl(JpaEntityInformation<T, ID> entityInfo, EntityManager em, EntityPathResolver resolver) {
        super(entityInfo, em);
        this.path = resolver.createPath(entityInfo.getJavaType());
        this.builder = new PathBuilder(this.path.getType(), this.path.getMetadata());
        this.querydsl = new Querydsl(em, this.builder);
        this.em = em;
    }

    @Transactional
    public long delete(Predicate predicate) {
        return ((DeleteClause)this.query().delete(this.path).where(new Predicate[]{predicate})).execute();
    }

    @Transactional(
            readOnly = true
    )
    public T findOne(FactoryExpression<T> factoryExpression, Predicate predicate) {
        return this.createQuery(new Predicate[]{predicate}).select(factoryExpression).fetchFirst();
    }

    @Transactional(
            readOnly = true
    )
    public List<T> findAll(FactoryExpression<T> factoryExpression, Predicate predicate) {
        JPQLQuery<?> queryItems = this.createQuery(new Predicate[]{predicate});
        return queryItems.select(factoryExpression).fetch();
    }

    @Transactional(
            readOnly = true
    )
    public List<T> findAll(FactoryExpression<T> factoryExpression, Predicate predicate, OrderSpecifier<?> orderSpecifier) {
        JPQLQuery<?> queryItems = this.createQuery(new Predicate[]{predicate});
        queryItems.orderBy(new OrderSpecifier[]{orderSpecifier});
        return queryItems.select(factoryExpression).fetch();
    }

    @Transactional(
            readOnly = true
    )
    public Page<T> findAll(FactoryExpression<T> factoryExpression, Predicate predicate, Pageable pageable) {
        JPQLQuery<?> countQuery = this.createQuery(new Predicate[]{predicate});
        JPQLQuery<?> q = this.querydsl.applyPagination(pageable, this.createQuery(new Predicate[]{predicate}));
        long total = countQuery.fetchCount();
        List<T> content = total > pageable.getOffset() ? q.select(factoryExpression).fetch() : Collections.emptyList();
        return new PageImpl(content, pageable, total);
    }

    public JPQLQueryFactory query() {
        return this.query;
    }

    static {
        DEFAULT_ENTITY_PATH_RESOLVER = SimpleEntityPathResolver.INSTANCE;
    }
}