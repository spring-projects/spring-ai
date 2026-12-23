/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.spring.scan;

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit Tests for {@link AnnotatedMethodDiscovery}.
 *
 * @author lance
 */
class AnnotatedMethodDiscoveryTests {

	@Test
	void testScanAnnotationMethod() {
		Set<Class<? extends Annotation>> annotations = Set.of(MyAnnotation.class, AnotherAnnotation.class);
		AnnotatedMethodDiscovery discovery = new AnnotatedMethodDiscovery(annotations);
		Set<Class<? extends Annotation>> scanned = discovery.scan(PlainClass.class);

		assertThat(scanned).containsExactlyInAnyOrder(MyAnnotation.class, AnotherAnnotation.class);
	}

	@Test
	void testReturnEmpty() {
		Set<Class<? extends Annotation>> annotations = Set.of(MyAnnotation.class);
		AnnotatedMethodDiscovery discovery = new AnnotatedMethodDiscovery(annotations);
		Set<Class<? extends Annotation>> scanned = discovery.scan(Set.class);

		assertThat(scanned).isEmpty();
	}

	@Target(ElementType.METHOD)
	@Retention(RetentionPolicy.RUNTIME)
	@interface MyAnnotation {

	}

	@Target(ElementType.METHOD)
	@Retention(RetentionPolicy.RUNTIME)
	@interface AnotherAnnotation {

	}

	static class PlainClass {

		@MyAnnotation
		public void methodA() {
		}

		@AnotherAnnotation
		public void methodB() {
		}

		public void methodC() {
		}

	}

}
