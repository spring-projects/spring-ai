/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.method.tool;

import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Map;
import java.util.Optional;

import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import org.springframework.core.KotlinDetector;
import org.springframework.core.MethodParameter;
import org.springframework.util.ConcurrentReferenceHashMap;

public final class ReactiveUtils {

	private ReactiveUtils() {
	}

	private static final Map<Type, Boolean> isReactiveOfVoidCache = new ConcurrentReferenceHashMap<>(256);

	private static final Map<Type, Boolean> isReactiveOfCallToolResultCache = new ConcurrentReferenceHashMap<>(256);

	/**
	 * Check if the given type is a reactive type containing Void (e.g., Mono<Void>,
	 * Flux<Void>, Publisher<Void>)
	 */
	public static boolean isReactiveReturnTypeOfVoid(Method method) {
		if (KotlinDetector.isSuspendingFunction(method)) {
			return new MethodParameter(method, -1).getParameterType() == void.class;
		}
		Type returnType = method.getGenericReturnType();
		if (isReactiveOfVoidCache.containsKey(returnType)) {
			return isReactiveOfVoidCache.get(returnType);
		}

		if (!(returnType instanceof ParameterizedType)) {
			isReactiveOfVoidCache.putIfAbsent(returnType, false);
			return false;
		}

		boolean isReactiveOfVoid = false;

		ParameterizedType parameterizedType = (ParameterizedType) returnType;
		Type rawType = parameterizedType.getRawType();

		// Check if raw type is a reactive type (Mono, Flux, or Publisher)
		if (rawType instanceof Class) {
			Class<?> rawClass = (Class<?>) rawType;
			if (Mono.class.isAssignableFrom(rawClass) || Flux.class.isAssignableFrom(rawClass)
					|| Publisher.class.isAssignableFrom(rawClass)) {

				Type[] typeArguments = parameterizedType.getActualTypeArguments();
				if (typeArguments.length == 1) {
					Type typeArgument = typeArguments[0];
					if (typeArgument instanceof Class) {
						isReactiveOfVoid = Void.class.equals(typeArgument) || void.class.equals(typeArgument);
					}
				}
			}
		}

		isReactiveOfVoidCache.putIfAbsent(returnType, isReactiveOfVoid);

		return isReactiveOfVoid;
	}

	/**
	 * Check if the given type is a reactive type containing CallToolResult (e.g.,
	 * Mono<CallToolResult>, Flux<CallToolResult>, Publisher<CallToolResult>)
	 */
	public static boolean isReactiveReturnTypeOfCallToolResult(Method method) {
		if (KotlinDetector.isSuspendingFunction(method)) {
			return CallToolResult.class.isAssignableFrom(new MethodParameter(method, -1).getParameterType());
		}

		Type returnType = method.getGenericReturnType();

		if (isReactiveOfCallToolResultCache.containsKey(returnType)) {
			return isReactiveOfCallToolResultCache.get(returnType);
		}

		if (!(returnType instanceof ParameterizedType)) {
			isReactiveOfCallToolResultCache.putIfAbsent(returnType, false);
			return false;
		}
		boolean isReactiveOfCallToolResult = false;

		ParameterizedType parameterizedType = (ParameterizedType) returnType;
		Type rawType = parameterizedType.getRawType();

		// Check if raw type is a reactive type (Mono, Flux, or Publisher)
		if (rawType instanceof Class) {
			Class<?> rawClass = (Class<?>) rawType;
			if (Mono.class.isAssignableFrom(rawClass) || Flux.class.isAssignableFrom(rawClass)
					|| Publisher.class.isAssignableFrom(rawClass)) {

				Type[] typeArguments = parameterizedType.getActualTypeArguments();
				if (typeArguments.length == 1) {
					Type typeArgument = typeArguments[0];
					if (typeArgument instanceof Class) {
						isReactiveOfCallToolResult = CallToolResult.class.isAssignableFrom((Class<?>) typeArgument);
					}
				}
			}
		}

		isReactiveOfCallToolResultCache.putIfAbsent(returnType, isReactiveOfCallToolResult);

		return isReactiveOfCallToolResult;
	}

	public static Optional<Type> getReactiveReturnTypeArgument(Method method) {
		if (KotlinDetector.isSuspendingFunction(method)) {
			return Optional.of(new MethodParameter(method, -1).getGenericParameterType());
		}

		Type returnType = method.getGenericReturnType();

		if (returnType instanceof ParameterizedType) {
			ParameterizedType parameterizedType = (ParameterizedType) returnType;
			Type rawType = parameterizedType.getRawType();

			// Check if raw type is a reactive type (Mono, Flux, or Publisher)
			if (rawType instanceof Class) {
				Class<?> rawClass = (Class<?>) rawType;
				if (Mono.class.isAssignableFrom(rawClass) || Flux.class.isAssignableFrom(rawClass)
						|| Publisher.class.isAssignableFrom(rawClass)) {

					return Optional.of(parameterizedType.getActualTypeArguments()[0]);
				}
			}
		}

		return Optional.empty();

	}

}
