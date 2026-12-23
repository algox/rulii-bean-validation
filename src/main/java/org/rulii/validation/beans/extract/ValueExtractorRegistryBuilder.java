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
package org.rulii.validation.beans.extract;

import jakarta.validation.valueextraction.ValueExtractor;
import org.rulii.lib.spring.util.Assert;

import java.util.ArrayList;
import java.util.List;

/**
 * Builder for a {@link ValueExtractorRegistry}.
 *
 * @author Max Arulananthan
 * @since 1.0
 */
public final class ValueExtractorRegistryBuilder {

    private final boolean registerDefaults;
    private final List<ValueExtractor<?>> extractors = new ArrayList<>();

    private ValueExtractorRegistryBuilder(boolean registerDefaults) {
        super();
        this.registerDefaults = registerDefaults;
    }

    /**
     * Builder for an empty registry.
     *
     * @return the builder.
     */
    public static ValueExtractorRegistryBuilder empty() {
        return new ValueExtractorRegistryBuilder(false);
    }

    /**
     * Builder for a registry pre-loaded with the spec's built-in extractors.
     *
     * @return the builder.
     */
    public static ValueExtractorRegistryBuilder standard() {
        return new ValueExtractorRegistryBuilder(true);
    }

    /**
     * Registers an extractor; replaces any extractor for the same container type and position.
     *
     * @param extractor the extractor.
     * @return this builder.
     */
    public ValueExtractorRegistryBuilder extractor(ValueExtractor<?> extractor) {
        Assert.notNull(extractor, "extractor cannot be null.");
        // A wrong extractor is refused here, where it is added, not at build().
        ValueExtractorDescriptor.of(extractor);
        extractors.add(extractor);
        return this;
    }

    /**
     * Builds a new registry; an extractor added to this builder afterwards does not reach it.
     *
     * @return the registry.
     */
    public ValueExtractorRegistry build() {
        ValueExtractorRegistry result = new DefaultValueExtractorRegistry(registerDefaults);

        for (ValueExtractor<?> extractor : extractors) {
            result.register(extractor);
        }

        return result;
    }
}
