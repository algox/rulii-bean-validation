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

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.Test;
import org.rulii.validation.beans.BeanValidator;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The elements of a set share one path ({@code items[].name}): each bad element counts in the resulting set of
 * violations, also when rule, message and path are the same.
 *
 * @author Max Arulananthan
 * @since 1.2
 */
public class SetElementViolationsTest {

    private final BeanValidator validator = BeanValidator.builder().build();
    private final Item first = new Item("", 0);
    private final Item second = new Item("", 0);

    public SetElementViolationsTest() {
        super();
    }

    public static class Item {

        @NotBlank
        private final String name;

        @Min(1)
        private final int quantity;

        public Item(String name, int quantity) {
            super();
            this.name = name;
            this.quantity = quantity;
        }
    }

    public static class OnTheElement {
        Set<@Valid Item> items;
    }

    public static class OnTheSet {
        @Valid Set<Item> items;
    }

    public static class OnACollection {
        @Valid Collection<Item> items;
    }

    public static class Texts {
        Set<@Size(min = 3) String> texts = new LinkedHashSet<>(List.of("a", "b"));
    }

    private static List<Object> leafBeans(Set<? extends ConstraintViolation<?>> violations, String property) {
        return violations.stream().filter(v -> v.getPropertyPath().toString().endsWith("." + property))
                .<Object>map(ConstraintViolation::getLeafBean).toList();
    }

    private void assertBothReported(Set<? extends ConstraintViolation<?>> violations) {
        assertEquals(4, violations.size());
        assertEquals(List.of(first, second), leafBeans(violations, "name"));
        assertEquals(List.of(first, second), leafBeans(violations, "quantity"));
    }

    @Test
    public void everyBadElementOfASetIsReported() {
        OnTheElement onTheElement = new OnTheElement();
        onTheElement.items = new LinkedHashSet<>(List.of(first, second));
        assertBothReported(validator.validate(onTheElement));

        OnTheSet onTheSet = new OnTheSet();
        onTheSet.items = new LinkedHashSet<>(List.of(first, second));
        assertBothReported(validator.validate(onTheSet));
    }

    @Test
    public void everyBadElementOfACollectionIsReported() {
        OnACollection onACollection = new OnACollection();
        onACollection.items = List.of(first, second);
        assertBothReported(validator.validate(onACollection));
    }

    @Test
    public void everyBadValueOfASetIsReported() {
        assertEquals(List.of("a", "b"), validator.validate(new Texts()).stream()
                .<Object>map(ConstraintViolation::getInvalidValue).toList());
    }
}
