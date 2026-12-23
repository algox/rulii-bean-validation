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
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.rulii.validation.beans.BeanValidator;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@code @Valid} on a container itself ({@code @Valid List<Item>}): a null element is nothing to validate, as with
 * {@code @Valid} on the type argument ({@code List<@Valid Item>}), and the elements after it are still validated.
 *
 * @author Max Arulananthan
 * @since 1.2
 */
public class CascadedNullElementTest {

    private final BeanValidator validator = BeanValidator.builder().build();

    public CascadedNullElementTest() {
        super();
    }

    public static class Item {

        @NotBlank
        private final String name;

        public Item(String name) {
            super();
            this.name = name;
        }

        public String getName() {
            return name;
        }
    }

    public static class Lists {
        @Valid List<Item> onTheList = items();
        List<@Valid Item> onTheElement = items();
        @Valid List<Item> onlyNull = Arrays.asList((Item) null);
    }

    public static class OtherContainers {
        @Valid Set<Item> set = new LinkedHashSet<>(items());
        @Valid Map<String, Item> map = new LinkedHashMap<>();

        public OtherContainers() {
            super();
            map.put("a", new Item("good"));
            map.put("b", null);
            map.put("c", new Item(""));
        }
    }

    public static class AnIterable {
        @Valid Iterable<Item> items = items();
    }

    public static class Optionals {
        @Valid Optional<Item> empty = Optional.empty();
        @Valid Optional<Item> bad = Optional.of(new Item(""));
    }

    public static class Service {

        public Service() {
            super();
        }

        public void place(@Valid List<Item> items) {}

        public @Valid List<Item> find() {
            return null;
        }
    }

    /** New items each time: an object reached by two paths is reported once per call. */
    private static List<Item> items() {
        return Arrays.asList(new Item("good"), null, new Item(""));
    }

    private static List<String> paths(Set<? extends ConstraintViolation<?>> violations) {
        return violations.stream().map(v -> v.getPropertyPath().toString()).sorted().toList();
    }

    @Test
    public void aNullElementOfAListIsSkipped() {
        assertEquals(List.of("onTheElement[2].name", "onTheList[2].name"), paths(validator.validate(new Lists())));
    }

    @Test
    public void aNullElementOfASetAMapOrAnIterableIsSkipped() {
        assertEquals(List.of("map[c].name", "set[].name"), paths(validator.validate(new OtherContainers())));
        assertEquals(List.of("items[2].name"), paths(validator.validate(new AnIterable())));
    }

    @Test
    public void anEmptyOptionalIsSkipped() {
        assertEquals(List.of("bad.name"), paths(validator.validate(new Optionals())));
    }

    @Test
    public void aNullElementOfAParameterOrAReturnValueIsSkipped() throws NoSuchMethodException {
        Service service = new Service();
        assertEquals(List.of("place.items[2].name"), paths(validator.forExecutables().validateParameters(service,
                Service.class.getMethod("place", List.class), new Object[] {items()})));
        assertEquals(List.of("find.<return value>[2].name"), paths(validator.forExecutables().validateReturnValue(service,
                Service.class.getMethod("find"), items())));
    }
}
