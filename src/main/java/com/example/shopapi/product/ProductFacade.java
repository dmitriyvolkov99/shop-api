package com.example.shopapi.product;

import com.example.shopapi.common.exception.notFound.ProductNotFoundException;
import com.example.shopapi.product.cache.ProductCacheKeyGenerator;
import com.example.shopapi.product.cache.ProductCacheService;
import com.example.shopapi.product.cache.ProductListCacheService;
import com.example.shopapi.product.dto.CreateProductRequest;
import com.example.shopapi.product.dto.ProductDetailResponse;
import com.example.shopapi.product.dto.ProductListResponse;
import com.example.shopapi.product.dto.ProductListResponsePage;
import com.example.shopapi.product.dto.UpdateProductRequest;
import com.example.shopapi.product.entities.Product;
import com.example.shopapi.product.enums.ProductStatus;
import com.example.shopapi.product.services.ProductService;
import com.example.shopapi.user.entities.User;
import com.example.shopapi.product.mappers.ProductMapper;
import com.example.shopapi.recentlyViewed.RecentlyViewedService;
import com.example.shopapi.searchHistory.SearchHistoryService;
import com.example.shopapi.auth.services.AuthorizationService;
import com.example.shopapi.auth.services.CurrentUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import com.example.shopapi.wishlist.WishlistService;


import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductFacade {

    private final ProductService productService;
    private final ProductMapper productMapper;
    private final AuthorizationService authorizationService;
    private final CurrentUserService currentUserService;
    private final RecentlyViewedService recentlyViewedService;
    private final SearchHistoryService searchHistoryService;
    private final ProductResponseAssembler productResponseAssembler;
    private final ProductCacheService productCacheService;
    private final ProductListCacheService productListCacheService;
    private final ProductCacheKeyGenerator productCacheKeyGenerator;
    private final WishlistService wishlistService;


    @Transactional
    public ProductDetailResponse createProduct(
            CreateProductRequest request,
            List<MultipartFile> files
    ) {
        User user = currentUserService.getCurrentUserEntity();

        Product product =
                productService.createProduct(
                        user,
                        request,
                        files
                );

        productListCacheService.evictAll();

        log.info("Product is created");

        return productMapper.toDetailResponse(product);
    }

    @Transactional
    public ProductDetailResponse getProduct(
            Long id
    ) {
        ProductDetailResponse cached = productCacheService.get(id);
        if (cached != null && cached.status() != ProductStatus.INACTIVE) {
            requireVisible(cached.status(), id);
            recordView(id);
            return cached;
        }

        Product product = productService.getProduct(id);
        requireVisible(product.getStatus(), id);
        recordView(id);
        ProductDetailResponse response = productMapper.toDetailResponse(product);
        productCacheService.put(response);
        return response;
    }

    private void requireVisible(ProductStatus status, Long id) {
        if (status == ProductStatus.INACTIVE && !authorizationService.isAdmin()) {
            throw new ProductNotFoundException(id);
        }
    }

    private void recordView(Long productId) {
        if (!authorizationService.isAuthenticated()) {
            return;
        }

        recentlyViewedService.addView(
                currentUserService.getCurrentUserEntity(),
                productId
        );
    }

    @Transactional
    public Page<ProductListResponse> getProducts(
            ProductFilter filter,
            Pageable pageable
    ) {
        if (!authorizationService.isAdmin()
                && (filter.getStatus() == null
                || filter.getStatus() == ProductStatus.INACTIVE)) {
            filter.setStatus(ProductStatus.ACTIVE);
        }

        if (authorizationService.isAuthenticated() && pageable.getPageNumber() == 0) {
            searchHistoryService.save(
                    currentUserService.getCurrentUserEntity(),
                    filter.getSearch()
            );
        }

        String cacheKey =
                productCacheKeyGenerator.generate(
                        filter,
                        pageable
                );


        ProductListResponsePage cached =
                productListCacheService.get(
                        cacheKey
                );

        if (cached != null) {
            List<ProductListResponse> content = cached.content();

            if (authorizationService.isAuthenticated() && !content.isEmpty()) {
                Set<Long> favorites = wishlistService.getWishlistProductIds(
                        currentUserService.getCurrentUserEntity(),
                        content.stream().map(ProductListResponse::id).toList()
                );
                content = content.stream()
                        .map(p -> p.withFavorite(favorites.contains(p.id())))
                        .toList();
            }

            return new PageImpl<>(
                    content,
                    pageable,
                    cached.totalElements()
            );
        }

        Page<Product> page =
                productService.getProducts(
                        filter,
                        pageable
                );

        User user = authorizationService.isAuthenticated()
                ? currentUserService.getCurrentUserEntity()
                : null;

        Page<ProductListResponse> response =
                productResponseAssembler.toPage(
                        page,
                        pageable,
                        user
                );

        ProductListResponsePage cachePage =
                new ProductListResponsePage(
                        response.getContent().stream()
                                .map(p -> p.withFavorite(false))
                                .toList(),
                        response.getNumber(),
                        response.getSize(),
                        response.getTotalElements(),
                        response.getTotalPages()
                );

        productListCacheService.put(
                cacheKey,
                cachePage
        );

        return response;
    }

    @Transactional
    public ProductDetailResponse updateProduct(
            Long id,
            UpdateProductRequest request,
            List<MultipartFile> files
    ) {
        Product product = productService.getProduct(id);

        authorizationService.requireProductAccess(product);

        Product updated =
                productService.updateProduct(
                        product,
                        request,
                        files
                );

        productCacheService.evict(updated.getId());
        productListCacheService.evictAll();

        log.info("Product is updated");

        return productMapper.toDetailResponse(updated);
    }

    @Transactional
    public void deactivate(Long id) {
        Product product = productService.getProduct(id);

        authorizationService.requireProductAccess(product);
        productService.deactivate(product);
        productCacheService.evict(product.getId());
        productListCacheService.evictAll();

        log.info("Product is deactivated");
    }

    @Transactional
    public ProductDetailResponse updateStock(
            Long id,
            int quantity
    ) {
        Product product = productService.getProduct(id);

        authorizationService.requireProductAccess(product);

        productService.increaseStock(
                product,
                quantity
        );

        productCacheService.evict(product.getId());
        productListCacheService.evictAll();

        log.info("Product stock is updated");

        return productMapper.toDetailResponse(product);
    }

}