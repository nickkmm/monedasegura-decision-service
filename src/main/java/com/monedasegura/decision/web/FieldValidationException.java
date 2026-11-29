package com.monedasegura.decision.web;

import java.util.List;

/**
 * A 400 for errors that bean validation cannot see, such as a rule condition. {@link ApiExceptionHandler} reports
 * the items in the same {@code errors} array as bean-validation errors.
 */
public class FieldValidationException extends RuntimeException {

	private final List<Item> errors;

	public FieldValidationException(List<Item> errors) {
		super("Invalid request content.");
		this.errors = List.copyOf(errors);
	}

	public List<Item> getErrors() {
		return errors;
	}

	public record Item(String field, String message) {
	}

}
