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

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.groups.Default;
import org.rulii.lib.spring.util.Assert;
import org.rulii.validation.beans.model.ConstraintDefinition;
import org.rulii.validation.beans.model.ExecutableDefinition;
import org.rulii.validation.beans.model.ExprDefinition;
import org.rulii.validation.beans.model.IllegalExecutableConstraintException;
import org.rulii.validation.beans.model.ParameterDefinition;
import org.rulii.validation.beans.model.ValidateDefinition;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What stands behind an interface of validations ({@link BeanValidator#createValidator(Class)}): a call validates
 * the arguments of the method as the interface declares it.
 *
 * @author Max Arulananthan
 * @since 1.2
 */
final class ValidatorInvocationHandler implements InvocationHandler {

    private static final Object[] NO_ARGUMENTS = {};

    private final Class<?> type;
    private final BeanValidator validator;
    private final Map<Method, MethodHandle> defaultMethods = new HashMap<>();

    ValidatorInvocationHandler(Class<?> type, BeanValidator validator) {
        super();
        Assert.notNull(type, "type cannot be null.");
        Assert.notNull(validator, "validator cannot be null.");
        Assert.isTrue(type.isInterface() && !type.isAnnotation(), "[" + type.getName() + "] is not an interface.");
        this.type = type;
        this.validator = validator;

        for (Method method : type.getMethods()) {
            if (!Modifier.isStatic(method.getModifiers())) check(method);
        }
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        if (method.getDeclaringClass() == Object.class) return invokeObjectMethod(proxy, method, args);

        Object[] arguments = args != null ? args : NO_ARGUMENTS;
        MethodHandle defaultMethod = defaultMethods.get(method);

        if (defaultMethod != null) return defaultMethod.bindTo(proxy).invokeWithArguments(arguments);

        BeanValidationResult<?> result = validator.forExecutables().validateParameters(type, proxy, method, arguments);

        if (method.getReturnType() != void.class) return result;
        if (!result.isEmpty()) throw new ConstraintViolationException(result);
        return null;
    }

    private Object invokeObjectMethod(Object proxy, Method method, Object[] args) {
        return switch (method.getName()) {
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            default -> toString();
        };
    }

    /**
     * Refuses a method whose call would not do what the method says.
     */
    private void check(Method method) {
        BeanValidator.ExecutableEntry entry = validator.executable(type, method);

        if (method.isDefault()) {
            if (entry != null) throw refused(method, "is a default method, which runs as it is written: what it declares would not be validated.");
            defaultMethods.put(method, handle(method));
            return;
        }

        if (method.getReturnType() != void.class && method.getReturnType() != BeanValidationResult.class) {
            throw refused(method, "must return void, to throw the violations, or BeanValidationResult, to return them.");
        }

        if (entry != null && entry.returnValueFlow != null) {
            throw refused(method, "declares validation for its return value, which is the result of validating its arguments.");
        }

        if (entry == null || entry.parametersFlow == null) {
            throw refused(method, "declares nothing to validate its arguments with: every call would pass.");
        }

        ExecutableDefinition definition = entry.rules.getDefinition();
        checkGroups(method, definition);
        if (!definition.getValidateRules().isEmpty() || !definition.getExprRules().isEmpty()) checkNames(method, definition);
    }

    /**
     * A default method, called on the interface itself; {@link InvocationHandler#invokeDefault} cannot when the
     * interface is package-private.
     */
    private static MethodHandle handle(Method method) {
        Class<?> declaringType = method.getDeclaringClass();

        try {
            return MethodHandles.privateLookupIn(declaringType, MethodHandles.lookup()).unreflectSpecial(method, declaringType);
        } catch (IllegalAccessException e) {
            throw new BeanValidationException("the default method [" + method + "] cannot be called: " + e.getMessage(), e);
        }
    }

    private static void checkGroups(Method method, ExecutableDefinition definition) {
        for (ValidateDefinition rule : definition.getValidateRules()) checkGroups(method, rule.getName(), rule.getGroups());
        for (ExprDefinition expr : definition.getExprRules()) checkGroups(method, expr.getName(), expr.getGroups());
        for (ConstraintDefinition constraint : definition.getCrossParameterConstraints()) checkGroups(method, constraint.getName(), constraint.getGroups());

        for (ParameterDefinition parameter : definition.getParameters()) {
            for (ConstraintDefinition constraint : parameter.getConstraints()) checkGroups(method, constraint.getName(), constraint.getGroups());
        }
    }

    private static void checkGroups(Method method, String name, Collection<Class<?>> groups) {
        if (groups.isEmpty() || groups.contains(Default.class)) return;
        throw refused(method, "declares [" + name + "] in the groups " + groups + ", but the methods of a validation service validate the"
                + " Default group: it would never run. Give it a method of its own; @Bind tells a shared rule which one is running.");
    }

    /**
     * The compiler keeps the parameter names of an interface's methods only when asked to; the rules bind by name.
     */
    private static void checkNames(Method method, ExecutableDefinition definition) {
        Parameter[] parameters = method.getParameters();
        List<ParameterDefinition> definitions = definition.getParameters();

        for (int i = 0; i < parameters.length; i++) {
            if (!parameters[i].isNamePresent() && parameters[i].getName().equals(definitions.get(i).getName())) {
                throw refused(method, "has rules that read its arguments by name, but the names were not compiled in: compile the interface"
                        + " with -parameters, or name each parameter with @Param.");
            }
        }
    }

    private static IllegalExecutableConstraintException refused(Method method, String message) {
        return new IllegalExecutableConstraintException(method, message);
    }

    @Override
    public String toString() {
        return "ValidationService{" + type.getName() + '}';
    }
}
