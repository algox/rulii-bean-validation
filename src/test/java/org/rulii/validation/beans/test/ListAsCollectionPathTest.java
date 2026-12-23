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
import jakarta.validation.Path;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.junit.jupiter.api.Test;
import org.rulii.validation.beans.BeanValidator;

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * A list declared as a {@code Collection} or an {@code Iterable}: the path of a cascaded element says which one it is
 * ({@code items[2].name}), as for a property declared as a {@code List}.
 *
 * @author Max Arulananthan
 * @since 1.2
 */
public class ListAsCollectionPathTest {

    private final BeanValidator validator = BeanValidator.builder().build();

    public ListAsCollectionPathTest() {
        super();
    }

    public static class Item {

        @NotBlank
        private final String name;

        public Item(String name) {
            super();
            this.name = name;
        }
    }

    public static class OnTheContainer {
        @Valid Collection<Item> collection = items();
        @Valid Iterable<Item> iterable = items();
    }

    public static class OnTheElement {
        Collection<@Valid Item> items = items();
    }

    public static class WithElementConstraint {
        Collection<@NotNull @Valid Item> items = items();
    }

    public static class HoldingASet {
        @Valid Collection<Item> items = new LinkedHashSet<>(items());
    }

    public static class Service {

        public Service() {
            super();
        }

        public void place(@Valid Collection<Item> items) {}

        public @Valid Collection<Item> find() {
            return null;
        }
    }

    /** The null element counts as a position. New items each time: an object reached by two paths is reported once per call. */
    private static List<Item> items() {
        return Arrays.asList(new Item("good"), null, new Item(""));
    }

    private static List<String> paths(Set<? extends ConstraintViolation<?>> violations) {
        return violations.stream().map(v -> v.getPropertyPath().toString()).sorted().toList();
    }

    private static Integer leafIndex(Set<? extends ConstraintViolation<?>> violations) {
        Path.Node leaf = null;
        for (Path.Node node : violations.iterator().next().getPropertyPath()) leaf = node;
        return leaf.getIndex();
    }

    @Test
    public void aCascadedElementOfAListIsReportedByItsIndex() {
        assertEquals(List.of("collection[2].name", "iterable[2].name"), paths(validator.validate(new OnTheContainer())));

        Set<ConstraintViolation<OnTheElement>> violations = validator.validate(new OnTheElement());
        assertEquals(List.of("items[2].name"), paths(violations));
        assertEquals(2, leafIndex(violations));
    }

    @Test
    public void aParameterOrAReturnValueIsReportedByItsIndex() throws NoSuchMethodException {
        Service service = new Service();
        assertEquals(List.of("place.items[2].name"), paths(validator.forExecutables().validateParameters(service,
                Service.class.getMethod("place", Collection.class), new Object[] {items()})));
        assertEquals(List.of("find.<return value>[2].name"), paths(validator.forExecutables().validateReturnValue(service,
                Service.class.getMethod("find"), items())));
    }

    @Test
    public void theElementsOwnConstraintsKeepThePathOfAnIterable() {
        assertEquals(List.of("items[2].name", "items[].<iterable element>"), paths(validator.validate(new WithElementConstraint())));
    }

    @Test
    public void anElementOfASetHasNoIndex() {
        Set<ConstraintViolation<HoldingASet>> violations = validator.validate(new HoldingASet());
        assertEquals(List.of("items[].name"), paths(violations));
        assertNull(leafIndex(violations));
    }
}
