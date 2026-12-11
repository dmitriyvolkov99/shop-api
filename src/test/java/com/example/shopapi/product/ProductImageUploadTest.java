package com.example.shopapi.product;

import com.example.shopapi.brand.Brand;
import com.example.shopapi.brand.BrandRepository;
import com.example.shopapi.category.Category;
import com.example.shopapi.category.CategoryRepository;
import com.example.shopapi.product.dto.ProductImageResponse;
import com.example.shopapi.product.entities.Product;
import com.example.shopapi.product.repositories.ProductRepository;
import com.example.shopapi.testconfig.IntegrationTest;
import com.example.shopapi.testdata.TestDataFactory;
import com.example.shopapi.user.CustomUserPrincipal;
import com.example.shopapi.user.entities.User;
import com.example.shopapi.user.enums.UserRole;
import com.example.shopapi.user.repositories.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ProductImageUploadTest extends IntegrationTest {

    @Value("${app.storage.upload-dir}")
    private String uploadDir;

    @Autowired
    private ProductImageFacade facade;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long productId;

    @BeforeEach
    void setUp() {
        User admin = TestDataFactory.validUser(passwordEncoder);
        admin.setUsername("admin");
        admin.setEmail("admin@test.com");
        admin.setRole(UserRole.ADMIN);
        admin = userRepository.saveAndFlush(admin);

        Brand brand = new Brand();
        brand.setName("Brand " + UUID.randomUUID());
        brand = brandRepository.saveAndFlush(brand);

        Category category = new Category();
        category.setName("Category " + UUID.randomUUID());
        category = categoryRepository.saveAndFlush(category);

        Product product = new Product();
        product.setName("Product " + UUID.randomUUID());
        product.setSku("P-" + UUID.randomUUID());
        product.setBrand(brand);
        product.setCategory(category);
        product.setUser(admin);
        product.setPrice(new BigDecimal("10.00"));

        productId = productRepository.saveAndFlush(product).getId();

        CustomUserPrincipal principal = new CustomUserPrincipal(admin);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        principal.getAuthorities()
                )
        );
    }

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();

        jdbcTemplate.execute(
                "TRUNCATE TABLE users, brands, categories RESTART IDENTITY CASCADE"
        );
    }

    @Test
    void should_persist_uploaded_images_and_remove_file_on_delete() throws IOException {
        facade.uploadImage(productId, png("first.png"), true);
        facade.uploadImage(productId, png("second.png"), false);

        List<ProductImageResponse> images = facade.getImages(productId);

        assertThat(images).hasSize(2);
        assertThat(fileOf(images.get(0))).exists();
        assertThat(fileOf(images.get(1))).exists();

        ProductImageResponse toDelete = images.get(1);

        facade.deleteImage(productId, toDelete.id());

        assertThat(facade.getImages(productId)).hasSize(1);
        assertThat(fileOf(toDelete)).doesNotExist();
        assertThat(fileOf(images.get(0))).exists();
    }

    private MockMultipartFile png(String name) throws IOException {
        BufferedImage image = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);

        return new MockMultipartFile("file", name, "image/png", out.toByteArray());
    }

    private Path fileOf(ProductImageResponse image) {
        return Path.of(uploadDir)
                .toAbsolutePath()
                .normalize()
                .resolve(image.imageUrl().substring("/uploads/".length()));
    }
}