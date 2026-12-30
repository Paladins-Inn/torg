/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.tool;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.aopalliance.intercept.MethodInterceptor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.aop.framework.autoproxy.AbstractBeanFactoryAwareAdvisingPostProcessor;
import org.springframework.aop.support.AopUtils;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.util.ReflectionUtils;
import org.springframework.util.StringUtils;

/**
 * Prepares the beans with {@code @McpTool} methods (ADR-070). It registers the {@link McpAccess} rule of each tool and
 * refuses a tool without a rule or with hints that contradict the rule, so that the application does not start. It
 * wraps the bean in a proxy that translates every exception of a tool method into a
 * {@link de.paladinsinn.torg.core.mcp.api.McpToolException}, because Spring AI would answer any other exception with
 * its message.
 */
public class McpToolBeanPostProcessor extends AbstractBeanFactoryAwareAdvisingPostProcessor {
    private final transient Supplier<McpAccessRegistry> rules;

    /**
     * @param rules  the registry of the access rules, resolved at the first tool bean.
     * @param errors the mapping of the failures, resolved at the first failure.
     */
    public McpToolBeanPostProcessor(final Supplier<McpAccessRegistry> rules, final Supplier<McpToolErrors> errors) {
        this.rules = rules;
        MethodInterceptor translator = invocation -> {
            try {
                return invocation.proceed();
            } catch (io.modelcontextprotocol.spec.McpError protocol) {
                throw protocol;
            } catch (Exception failure) {
                throw errors.get().translate(failure);
            }
        };
        this.advisor = new DefaultPointcutAdvisor(AnnotationMatchingPointcut.forMethodAnnotation(McpTool.class),
                translator);
        setProxyTargetClass(true);
        setBeforeExistingAdvisors(true);
    }

    @Override
    public Object postProcessAfterInitialization(final Object bean, final String beanName) {
        List<Method> tools = new ArrayList<>();
        ReflectionUtils.doWithMethods(AopUtils.getTargetClass(bean), tools::add,
                method -> AnnotationUtils.findAnnotation(method, McpTool.class) != null);
        tools.forEach(method -> rules.get().register(rule(method)));
        return super.postProcessAfterInitialization(bean, beanName);
    }

    /**
     * @param method a method with {@code @McpTool}.
     * @return the access rule of the method.
     * @throws IllegalStateException if the method has no {@link McpAccess} or hints that contradict it.
     */
    static McpAccessRule rule(final Method method) {
        McpTool tool = AnnotationUtils.findAnnotation(method, McpTool.class);
        String name = StringUtils.hasText(tool.name()) ? tool.name() : method.getName();
        McpAccess access = AnnotationUtils.findAnnotation(method, McpAccess.class);
        if (access == null) {
            throw new IllegalStateException("The MCP tool " + name + " has no @McpAccess.");
        }
        McpAccessRule rule = McpAccessRule.of(name, access);
        McpTool.McpAnnotations hints = tool.annotations();
        boolean readHintsWrong = !rule.write() && (!hints.readOnlyHint() || hints.destructiveHint());
        boolean writeHintsWrong = rule.write() && hints.readOnlyHint();
        // A destructive tool that does not write fails twice: on readOnlyHint or on destructiveHint.
        if (readHintsWrong || writeHintsWrong || rule.destructive() != hints.destructiveHint()
                || rule.openWorld() != hints.openWorldHint()) {
            throw new IllegalStateException("The hints of the MCP tool " + name + " contradict its @McpAccess.");
        }
        return rule;
    }
}
