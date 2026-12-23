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
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;
import jakarta.validation.groups.ConvertGroup;
import jakarta.validation.groups.Default;
import org.junit.jupiter.api.Test;
import org.rulii.annotation.Param;
import org.rulii.registry.RuleRegistry;
import org.rulii.rule.Rule;
import org.rulii.validation.RuleViolations;
import org.rulii.validation.Severity;
import org.rulii.validation.beans.BeanValidationResult;
import org.rulii.validation.beans.BeanValidator;
import org.rulii.validation.beans.Bind;
import org.rulii.validation.beans.Expr;
import org.rulii.validation.beans.Validate;
import org.rulii.validation.beans.ValidateRuleNotFoundException;
import org.rulii.validation.beans.ValidationService;
import org.rulii.validation.beans.model.IllegalExecutableConstraintException;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.rulii.model.action.Actions.action;
import static org.rulii.model.condition.Conditions.condition;

/**
 * Interfaces whose methods are validations ({@link BeanValidator#createValidator(Class)}): what a call validates,
 * what happens to the violations, and which methods are refused.
 *
 * @author Max Arulananthan
 * @since 1.2
 */
public class CreateValidatorTest {

    private static final List<String> MODES = new ArrayList<>();

    private static final RuleRegistry REGISTRY = RuleRegistry.builder()
            .register(Rule.builder().name("withinLimit")
                    .given(condition((Integer total, Integer limit) -> total == null || total <= limit))
                    .otherwise(action((RuleViolations violations, Integer limit) ->
                            violations.add("withinLimit", "over", Severity.ERROR, "over " + limit)))
                    .build())
            .register(Rule.builder().name("grows")
                    .given(condition((Integer current, Integer previous) -> current > previous))
                    .otherwise(action((RuleViolations violations) ->
                            violations.add("grows", "grows", Severity.ERROR, "must grow")))
                    .build())
            .register(Rule.builder().name("orderRule")
                    .given(condition((String mode) -> MODES.add(mode)))
                    .build())
            .build();

    private final BeanValidator beanValidator = BeanValidator.builder().registry(REGISTRY).build();
    private final OrderValidator validator = beanValidator.createValidator(OrderValidator.class);

    public CreateValidatorTest() {
        super();
    }

    public interface OnCreate {}

    public static class Order {

        @NotBlank
        private final String code;

        @Null(groups = OnCreate.class)
        private final Integer id;

        public Order(String code, Integer id) {
            super();
            this.code = code;
            this.id = id;
        }
    }

    @Validate("orderRule")
    public static class Ruled {

        public Ruled() {
            super();
        }
    }

    @ValidationService
    public interface OrderValidator {

        @Validate("withinLimit") @Bind(name = "limit", value = "500", type = Integer.class)
        void canPlace(@Param("order") @NotNull @Valid Order order, @Param("total") Integer total);

        @Validate("withinLimit") @Bind(name = "limit", value = "2000", type = Integer.class)
        BeanValidationResult<?> checkBulk(@Param("order") @NotNull @Valid Order order, @Param("total") Integer total);

        // Two parameters of one type: only the names tell them apart.
        @Validate("grows")
        void grows(@Param("previous") Integer previous, @Param("current") Integer current);

        @Expr(value = "#{total > 10}", lang = "jakarta-el", errorCode = "total.small", message = "too small")
        void worthIt(@Param("total") Integer total);

        void quantity(@Min(1) int quantity);

        void create(@Param("order") @Valid @ConvertGroup(from = Default.class, to = OnCreate.class) Order order);

        @Bind(name = "mode", value = "create")
        void createRuled(@Valid Ruled ruled);

        @Bind(name = "mode", value = "update")
        void updateRuled(@Valid Ruled ruled);

        @Validate("noSuchRule")
        void unknownRule(@Param("total") Integer total);

        default void canPlaceAndGrows(Order order, Integer total) {
            canPlace(order, total);
            grows(0, total);
        }

        static String describe() {
            return "not a validation";
        }
    }

    interface PackagePrivate extends OrderValidator {

        void name(@NotBlank String name);

        default String greeting(String name) {
            name(name);
            return "hello " + name;
        }
    }

    interface ReturnsBoolean { boolean check(@NotNull String text); }

    interface NothingDeclared { void check(String text); }

    interface OnlyBind { @Bind(name = "limit", value = "1") void check(String text); }

    interface OnTheReturnValue { @NotNull BeanValidationResult<?> check(@NotNull String text); }

    interface OnADefaultMethod { default void check(@NotNull String text) {} }

    interface RuleInAGroup { @Validate(value = "withinLimit", groups = OnCreate.class) void check(@Param("total") Integer total); }

    interface ConstraintInAGroup { void check(@NotNull(groups = OnCreate.class) String text); }

    interface NamesNotCompiled { @Validate("withinLimit") void check(Integer total); }

    private static Set<String> violations(Runnable call) {
        return report(assertThrows(ConstraintViolationException.class, call::run).getConstraintViolations());
    }

    private static Set<String> report(Set<? extends ConstraintViolation<?>> violations) {
        return Set.copyOf(violations.stream().map(v -> v.getPropertyPath() + ": " + v.getMessage()).toList());
    }

    private void refused(Class<?> type, String message) {
        IllegalExecutableConstraintException e = assertThrows(IllegalExecutableConstraintException.class,
                () -> beanValidator.createValidator(type));
        assertTrue(e.getMessage().contains(message), e.getMessage());
        assertEquals("check", e.getExecutable().getName());
    }

    @Test
    public void aVoidMethodThrowsTheViolations() {
        validator.canPlace(new Order("A1", null), 100);
        assertEquals(Set.of("canPlace.order.code: must not be blank", "canPlace.<cross-parameter>: over 500"),
                violations(() -> validator.canPlace(new Order("", null), 900)));
        assertEquals(Set.of("canPlace.order: must not be null"), violations(() -> validator.canPlace(null, 1)));
        assertEquals(1, violations(() -> validator.quantity(0)).size());
    }

    @Test
    public void aMethodReturningAResultReturnsTheViolations() {
        assertTrue(validator.checkBulk(new Order("A1", null), 900).isEmpty(), "its own limit");
        BeanValidationResult<?> result = validator.checkBulk(new Order("", null), 3000);
        assertEquals(Set.of("checkBulk.order.code: must not be blank", "checkBulk.<cross-parameter>: over 2000"), report(result));
        assertSame(validator, result.getRootBean());
        assertEquals(OrderValidator.class, result.iterator().next().getRootBeanClass());
    }

    @Test
    public void rulesAndScriptsReadTheArgumentsByTheNamesTheInterfaceGives() {
        validator.grows(1, 2);
        assertEquals(Set.of("grows.<cross-parameter>: must grow"), violations(() -> validator.grows(2, 1)));
        validator.worthIt(11);
        assertEquals(Set.of("worthIt.<cross-parameter>: too small"), violations(() -> validator.worthIt(10)));
    }

    @Test
    public void aBindingOfTheMethodReachesTheRulesOfAnArgument() {
        MODES.clear();
        validator.createRuled(new Ruled());
        validator.updateRuled(new Ruled());
        assertEquals(List.of("create", "update"), MODES);
    }

    @Test
    public void aParameterMayConvertTheGroup() {
        validator.create(new Order("", null));
        assertEquals(Set.of("create.order.id: must be absent"), violations(() -> validator.create(new Order("", 7))));
    }

    @Test
    public void anUnknownRuleNameFailsTheCall() {
        assertThrows(ValidateRuleNotFoundException.class, () -> validator.unknownRule(1));
    }

    @Test
    public void aDefaultMethodRunsAsWritten() {
        validator.canPlaceAndGrows(new Order("A1", null), 5);
        assertEquals(Set.of("grows.<cross-parameter>: must grow"),
                violations(() -> validator.canPlaceAndGrows(new Order("A1", null), 0)));
    }

    @Test
    public void aPackagePrivateInterfaceAndInheritedMethodsWork() {
        PackagePrivate child = beanValidator.createValidator(PackagePrivate.class);
        assertEquals("hello Ann", child.greeting("Ann"));
        assertEquals(1, violations(() -> child.greeting("")).size());
        child.canPlaceAndGrows(new Order("A1", null), 5);
        assertEquals(1, violations(() -> child.canPlace(new Order("A1", null), 900)).size());
    }

    @Test
    public void theInstanceIsAnOrdinaryObject() {
        assertEquals(validator, validator);
        assertNotEquals(validator, beanValidator.createValidator(OrderValidator.class));
        assertNotEquals(null, validator);
        assertEquals(1, Set.of(validator).size());
        assertEquals(validator.hashCode(), validator.hashCode());
        assertTrue(validator.toString().contains(OrderValidator.class.getName()));
    }

    @Test
    public void aMethodThatCannotDoWhatItSaysIsRefused() {
        refused(ReturnsBoolean.class, "must return void");
        refused(NothingDeclared.class, "every call would pass");
        refused(OnlyBind.class, "every call would pass");
        refused(OnTheReturnValue.class, "for its return value");
        refused(OnADefaultMethod.class, "is a default method");
        refused(RuleInAGroup.class, "it would never run");
        refused(ConstraintInAGroup.class, "it would never run");
        refused(NamesNotCompiled.class, "-parameters");
    }

    @Test
    public void onlyAnInterfaceIsAccepted() {
        assertThrows(IllegalArgumentException.class, () -> beanValidator.createValidator(null));
        assertThrows(IllegalArgumentException.class, () -> beanValidator.createValidator(Order.class));
        assertThrows(IllegalArgumentException.class, () -> beanValidator.createValidator(ValidationService.class));
    }
}
