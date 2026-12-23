/*
 * This software is licensed under the Apache 2 license, quoted below.
 *
 * Copyright (c) 1999-2026, Algorithmx Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.rulii.validation.beans.test;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Negative;
import jakarta.validation.constraints.NegativeOrZero;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.junit.jupiter.api.Test;
import org.rulii.validation.beans.BeanValidator;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@code NaN} is no number, so it is within no bound and has no sign: it fails every bound and sign constraint, as
 * with Hibernate Validator.
 *
 * @author Max Arulananthan
 * @since 1.2
 */
public class NaNConstraintTest {

    private static final List<String> ALL = List.of("decimalMax", "decimalMin", "max", "min", "negative", "negativeOrZero",
            "positive", "positiveOrZero");

    private final BeanValidator validator = BeanValidator.builder().build();

    public NaNConstraintTest() {
        super();
    }

    public static class Doubles {
        @Min(1) Double min;
        @Max(9) Double max;
        @DecimalMin("1") Double decimalMin;
        @DecimalMax("9") Double decimalMax;
        @Positive Double positive;
        @PositiveOrZero Double positiveOrZero;
        @Negative Double negative;
        @NegativeOrZero Double negativeOrZero;

        public Doubles(Double value) {
            super();
            min = max = decimalMin = decimalMax = positive = positiveOrZero = negative = negativeOrZero = value;
        }
    }

    public static class Floats {
        @Min(1) Float min;
        @Max(9) Float max;
        @DecimalMin("1") Float decimalMin;
        @DecimalMax("9") Float decimalMax;
        @Positive Float positive;
        @PositiveOrZero Float positiveOrZero;
        @Negative Float negative;
        @NegativeOrZero Float negativeOrZero;

        public Floats(Float value) {
            super();
            min = max = decimalMin = decimalMax = positive = positiveOrZero = negative = negativeOrZero = value;
        }
    }

    private List<String> failed(Object bean) {
        return validator.validate(bean).stream().map(v -> v.getPropertyPath().toString()).sorted().toList();
    }

    @Test
    public void nanFailsEveryBoundAndSign() {
        assertEquals(ALL, failed(new Doubles(Double.NaN)));
        assertEquals(ALL, failed(new Floats(Float.NaN)));
    }

    @Test
    public void infinityAndNumbersAreCompared() {
        assertEquals(List.of("decimalMax", "max", "negative", "negativeOrZero"), failed(new Doubles(Double.POSITIVE_INFINITY)));
        assertEquals(List.of("decimalMin", "min", "positive", "positiveOrZero"), failed(new Doubles(Double.NEGATIVE_INFINITY)));
        assertEquals(List.of("negative", "negativeOrZero"), failed(new Doubles(5.0)));
        assertEquals(List.of("negative", "negativeOrZero"), failed(new Floats(5.0f)));
    }
}
