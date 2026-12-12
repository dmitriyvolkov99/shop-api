package com.example.shopapi.product.cache;

import com.example.shopapi.product.ProductFilter;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.util.DigestUtils;

@Component
public class ProductCacheKeyGenerator {

    public String generate(
            ProductFilter filter,
            Pageable pageable
    ) {
        String attributes = filter.getAttributes() == null
                ? ""
                : new java.util.TreeMap<>(filter.getAttributes())
                .entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue().stream().sorted().toList())
                .collect(java.util.stream.Collectors.joining(","));

        String raw =
                String.join(":",
                        String.valueOf(filter.getSearch()),
                        String.valueOf(filter.getCategoryId()),
                        String.valueOf(filter.getUserId()),
                        String.valueOf(filter.getMinPrice()),
                        String.valueOf(filter.getMaxPrice()),
                        String.valueOf(filter.getStatus()),
                        String.valueOf(filter.getBrand()),
                        String.valueOf(filter.getSku()),
                        String.valueOf(filter.getMinRating()),
                        String.valueOf(filter.getInStock()),
                        String.valueOf(filter.getDiscounted()),
                        String.valueOf(filter.getSort()),
                        attributes,
                        pageable.getPageNumber() + "",
                        pageable.getPageSize() + "",
                        pageable.getSort().toString()
                );

        return DigestUtils
                .md5DigestAsHex(
                        raw.getBytes()
                );
    }
}