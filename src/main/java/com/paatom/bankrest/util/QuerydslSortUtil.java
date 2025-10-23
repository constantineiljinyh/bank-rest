package com.paatom.bankrest.util;

import com.querydsl.core.types.Order;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.dsl.ComparableExpressionBase;
import com.querydsl.core.types.dsl.PathBuilder;
import org.springframework.data.domain.Sort;

import java.util.ArrayList;
import java.util.List;

public final class QuerydslSortUtil {
    private QuerydslSortUtil() {}

    public static OrderSpecifier<?>[] toOrderSpecifiers(Sort sort, Class<?> domainClass, String alias) {
        if (sort == null || sort.isUnsorted()) return new OrderSpecifier<?>[0];

        PathBuilder<?> root = new PathBuilder<>(domainClass, alias);
        List<OrderSpecifier<?>> list = new ArrayList<>();

        for (Sort.Order o : sort) {
            Order direction = o.isAscending() ? Order.ASC : Order.DESC;

            String property = o.getProperty();
            String[] parts = property.split("\\.");

            PathBuilder<?> parent = root;
            for (int i = 0; i < parts.length - 1; i++) {
                parent = parent.get(parts[i], Object.class);
            }
            String last = parts[parts.length - 1];

            ComparableExpressionBase<?> comparable = parent.getComparable(last, Comparable.class);

            list.add(new OrderSpecifier<>(direction, comparable));
        }

        return list.toArray(OrderSpecifier[]::new);
    }
}