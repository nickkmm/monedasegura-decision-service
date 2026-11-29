package com.monedasegura.decision.customer;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CustomerMaskerTests {

	@Test
	void keepsTheFirstWordAndMasksTheOthers() {
		assertThat(CustomerMasker.maskedName("María Fernanda Gómez")).isEqualTo("María F*** G***");
	}

	@Test
	void keepsASingleWordName() {
		assertThat(CustomerMasker.maskedName("Cher")).isEqualTo("Cher");
	}

	@Test
	void collapsesExtraSpaces() {
		assertThat(CustomerMasker.maskedName("  María   Fernanda  Gómez ")).isEqualTo("María F*** G***");
	}

	@Test
	void keepsTheLastFourCharactersOfTheDocument() {
		assertThat(CustomerMasker.maskedDocument("1144094821")).isEqualTo("****4821");
	}

}
