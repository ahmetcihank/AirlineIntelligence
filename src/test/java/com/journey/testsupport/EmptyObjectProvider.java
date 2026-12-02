package com.journey.testsupport;

import org.springframework.beans.factory.ObjectProvider;

/**
 * An {@link ObjectProvider} with nothing in it.
 *
 * <p>Stands in for the optional SPI collaborators the journey module resolves lazily. The point of
 * those being optional is that the engine works with nobody registered, so the unit tests exercise
 * exactly that case rather than mocking a provider that always answers.
 */
public final class EmptyObjectProvider<T> implements ObjectProvider<T> {

	public static <T> ObjectProvider<T> empty() {
		return new EmptyObjectProvider<>();
	}

	@Override
	public T getObject() {
		throw new org.springframework.beans.factory.NoSuchBeanDefinitionException("none registered");
	}

	@Override
	public T getObject(Object... args) {
		throw new org.springframework.beans.factory.NoSuchBeanDefinitionException("none registered");
	}

	@Override
	public T getIfAvailable() {
		return null;
	}

	@Override
	public T getIfUnique() {
		return null;
	}

	@Override
	public java.util.stream.Stream<T> stream() {
		return java.util.stream.Stream.empty();
	}
}
