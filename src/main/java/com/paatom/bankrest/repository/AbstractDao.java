package com.paatom.bankrest.repository;

import com.paatom.bankrest.entity.AbstractEntity;
import jakarta.persistence.EntityManager;
import org.springframework.data.jpa.repository.support.JpaEntityInformation;
import org.springframework.data.jpa.repository.support.JpaEntityInformationSupport;

import java.io.Serializable;

public abstract class AbstractDao<T extends AbstractEntity<I>, I extends Serializable>
        extends CustomQueryDslJpaRepositoryImpl<T, I> {

    public AbstractDao(Class<T> entityClass, EntityManager em) {
        super(entityInformation(entityClass, em), em);
    }

    @SuppressWarnings("unchecked")
    private static <T, I extends Serializable> JpaEntityInformation<T, I>
    entityInformation(Class<T> entityClass, EntityManager em) {
        return (JpaEntityInformation<T, I>) JpaEntityInformationSupport.getEntityInformation(entityClass, em);
    }
}