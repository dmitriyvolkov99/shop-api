package com.example.shopapi.promotion.calculation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

public final class MoneySplitter {

    private MoneySplitter() {
    }

    /**
     * Делит total между позициями пропорционально весам.
     * Сумма результата ровно равна total (с точностью до копейки).
     */
    public static List<BigDecimal> split(
            BigDecimal total,
            List<BigDecimal> weights
    ) {
        int n = weights.size();
        List<BigDecimal> result = new ArrayList<>(n);

        BigDecimal weightSum = weights.stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (n == 0 || weightSum.signum() <= 0 || total.signum() <= 0) {
            for (int i = 0; i < n; i++) {
                result.add(BigDecimal.valueOf(0, 2));
            }
            return result;
        }

        BigDecimal totalCents = total
                .setScale(2, RoundingMode.HALF_UP)
                .movePointRight(2);

        long[] cents = new long[n];
        BigDecimal[] remainders = new BigDecimal[n];
        long allocated = 0;

        for (int i = 0; i < n; i++) {
            BigDecimal exact = totalCents
                    .multiply(weights.get(i))
                    .divide(weightSum, 10, RoundingMode.DOWN);

            BigDecimal floor = exact.setScale(0, RoundingMode.DOWN);

            cents[i] = floor.longValueExact();
            remainders[i] = exact.subtract(floor);
            allocated += cents[i];
        }

        long leftover = totalCents.longValueExact() - allocated;

        int[] order = IntStream.range(0, n)
                .boxed()
                .sorted(
                        Comparator
                                .<Integer, BigDecimal>comparing(i -> remainders[i])
                                .reversed()
                                .thenComparing(i -> i)
                )
                .mapToInt(Integer::intValue)
                .toArray();

        for (int k = 0; k < leftover; k++) {
            cents[order[k % n]]++;
        }

        for (int i = 0; i < n; i++) {
            result.add(BigDecimal.valueOf(cents[i], 2));
        }

        return result;
    }
}