package com.paatom.bankrest.repository;

import com.paatom.bankrest.entity.QUserEntity;
import com.paatom.bankrest.entity.UserEntity;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class UserDao extends AbstractDao<UserEntity, UUID> {

    public UserDao(jakarta.persistence.EntityManager em) {
        super(UserEntity.class, em);
    }

    public Optional<UserEntity> findByUsername(String username) {
        QUserEntity u = QUserEntity.userEntity;
        UserEntity e = query()
                .selectFrom(u)
                .where(u.username.eq(username))
                .fetchOne();
        return Optional.ofNullable(e);
    }

    public boolean existsByUsername(String username) {
        QUserEntity u = QUserEntity.userEntity;
        Integer one = query()
                .selectOne()
                .from(u)
                .where(u.username.eq(username))
                .fetchFirst();
        return one != null;
    }
}