/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.spring.scan;

import java.lang.annotation.Annotation;
import java.util.HashSet;
import java.util.Set;

import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.util.ReflectionUtils;

class AnnotatedMethodDiscovery {

	protected final Set<Class<? extends Annotation>> targetAnnotations;

	AnnotatedMethodDiscovery(Set<Class<? extends Annotation>> targetAnnotations) {
		this.targetAnnotations = targetAnnotations;
	}

	protected Set<Class<? extends Annotation>> scan(Class<?> beanClass) {
		Set<Class<? extends Annotation>> foundAnnotations = new HashSet<>();

		// Scan all methods in the bean class
		ReflectionUtils.doWithMethods(beanClass, method -> {
			this.targetAnnotations.forEach(annotationType -> {
				if (AnnotationUtils.findAnnotation(method, annotationType) != null) {
					foundAnnotations.add(annotationType);
				}
			});
		});
		return foundAnnotations;
	}

}
