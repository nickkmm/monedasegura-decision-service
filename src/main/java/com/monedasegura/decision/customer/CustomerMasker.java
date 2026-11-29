package com.monedasegura.decision.customer;

import java.util.ArrayList;
import java.util.List;

/**
 * The only way customer personal data leaves the service: the full name and the document number are masked.
 */
public final class CustomerMasker {

	private static final String MASK = "***";

	private CustomerMasker() {
	}

	public static CustomerResponse mask(Customer customer) {
		return new CustomerResponse(customer.getId(), maskedName(customer.getFullName()),
				maskedDocument(customer.getDocumentNumber()), customer.getHomeCity(), customer.getCreatedAt());
	}

	/** Keeps the first word and turns every other one into its first character plus {@code ***}. */
	public static String maskedName(String fullName) {
		String[] words = fullName.trim().split("\s+");
		List<String> masked = new ArrayList<>();
		masked.add(words[0]);
		for (int i = 1; i < words.length; i++) {
			masked.add(words[i].substring(0, words[i].offsetByCodePoints(0, 1)) + MASK);
		}
		return String.join(" ", masked);
	}

	/** {@code ****} plus the last 4 characters of the document. */
	public static String maskedDocument(String documentNumber) {
		return "****" + documentNumber.substring(Math.max(0, documentNumber.length() - 4));
	}

}
