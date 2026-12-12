package com.example.shopapi.promotion.calculation;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class MoneySplitterTest {

    @Test
    void should_split_three_equal_items_without_losing_a_cent() {
        List<BigDecimal> shares = MoneySplitter.split(
                new BigDecimal("100.00"),
                List.of(BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN)
        );

        assertThat(sum(shares)).isEqualByComparingTo("100.00");
        assertThat(shares).containsExactly(
                new BigDecimal("33.34"),
                new BigDecimal("33.33"),
                new BigDecimal("33.33")
        );
    }

    @Test
    void should_split_proportionally_to_weights() {
        List<BigDecimal> shares = MoneySplitter.split(
                new BigDecimal("10.00"),
                List.of(new BigDecimal("30.00"), new BigDecimal("70.00"))
        );

        assertThat(shares).containsExactly(
                new BigDecimal("3.00"),
                new BigDecimal("7.00")
        );
    }

    @Test
    void should_return_zeros_for_empty_or_zero_input() {
        assertThat(MoneySplitter.split(BigDecimal.TEN, List.of())).isEmpty();

        assertThat(MoneySplitter.split(BigDecimal.ZERO, List.of(BigDecimal.ONE)))
                .containsExactly(new BigDecimal("0.00"));

        assertThat(MoneySplitter.split(BigDecimal.TEN, List.of(BigDecimal.ZERO)))
                .containsExactly(new BigDecimal("0.00"));
    }

    @Test
    void should_always_sum_exactly_to_total_for_random_inputs() {
        Random random = new Random(42);

        for (int run = 0; run < 500; run++) {
            int n = 1 + random.nextInt(8);
            List<BigDecimal> weights = new ArrayList<>();

            for (int i = 0; i < n; i++) {
                weights.add(BigDecimal.valueOf(1 + random.nextInt(100_000), 2));
            }

            BigDecimal total = BigDecimal.valueOf(1 + random.nextInt(500_000), 2);

            List<BigDecimal> shares = MoneySplitter.split(total, weights);

            assertThat(sum(shares)).isEqualByComparingTo(total);
            assertThat(shares).allSatisfy(s -> assertThat(s.signum()).isGreaterThanOrEqualTo(0));
        }
    }

    private BigDecimal sum(List<BigDecimal> values) {
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}