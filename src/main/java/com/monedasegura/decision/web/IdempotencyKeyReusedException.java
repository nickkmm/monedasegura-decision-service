package com.monedasegura.decision.web;

public class IdempotencyKeyReusedException extends RuntimeException {

	public IdempotencyKeyReusedException(String message) {
		super(message);
	}

}
