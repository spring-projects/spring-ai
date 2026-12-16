/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.spring.scan;

import java.lang.annotation.Annotation;
import java.util.Set;

import org.springframework.aop.support.AopUtils;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.util.Assert;

/**
 * @author Christian Tzolov
 * @author Josh Long
 */
public abstract class AbstractAnnotatedMethodBeanPostProcessor extends AnnotatedMethodDiscovery
		implements BeanPostProcessor {

	private final AbstractMcpAnnotatedBeans registry;

	public AbstractAnnotatedMethodBeanPostProcessor(AbstractMcpAnnotatedBeans registry,
			Set<Class<? extends Annotation>> targetAnnotations) {
		super(targetAnnotations);
		Assert.notNull(registry, "AnnotatedBeanRegistry must not be null");
		Assert.notEmpty(targetAnnotations, "Target annotations must not be empty");
		this.registry = registry;
	}

	@Override
	public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
		Class<?> beanClass = AopUtils.getTargetClass(bean); // Handle proxied beans
		Set<Class<? extends Annotation>> foundAnnotations = scan(beanClass);
		// Register the bean if it has any of our target annotations
		if (!foundAnnotations.isEmpty()) {
			this.registry.addMcpAnnotatedBean(bean, foundAnnotations);
		}

		return bean;
	}

}
