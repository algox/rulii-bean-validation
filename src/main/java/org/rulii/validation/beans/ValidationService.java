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
package org.rulii.validation.beans;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks an interface whose methods are validations: calling one validates its arguments, bound by parameter
 * name, against what the method declares. There is nothing to implement: rulii-spring finds the interface in
 * the packages it scans for rules and registers a bean of its type; without Spring,
 * {@link BeanValidator#createValidator(Class)} creates the instance.
 *
 * <pre>{@code
 * @ValidationService
 * public interface OrderValidator {
 *
 *     @Validate("withinLimit") @Bind(name = "limit", value = "500", type = Integer.class)
 *     void canPlace(@NotNull @Valid Order order, Customer customer);
 *
 *     @Validate("withinLimit") @Bind(name = "limit", value = "2000", type = Integer.class)
 *     BeanValidationResult<?> checkBulkOrder(@NotNull @Valid Order order, Customer customer);
 * }
 * }</pre>
 *
 * <p>A method takes everything a validated method does: {@link Validate @Validate}, {@link Bind @Bind},
 * {@link Expr @Expr}, constraints and {@code @Valid} on the parameters, and cross-parameter constraints. Its
 * return type says what happens to the violations: a {@code void} method throws a
 * {@link jakarta.validation.ConstraintViolationException}, a method returning {@link BeanValidationResult}
 * returns them. A {@code default} method is plain Java and may call the others.</p>
 *
 * <p>The methods validate the {@code Default} group. A method that could not do what it says is refused when
 * the instance is created, see {@link BeanValidator#createValidator(Class)}.</p>
 *
 * @author Max Arulananthan
 * @since 1.2
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface ValidationService {
}
