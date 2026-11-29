package com.monedasegura.decision.customer;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

	/**
	 * The customers whose home city or first name matches the {@code ILIKE} {@code pattern} (backslash escapes),
	 * ordered by city, then id. The document number and the other words of the name are never searched.
	 */
	@Query(value = """
			SELECT * FROM customer
			WHERE home_city ILIKE :pattern ESCAPE '\\'
			   OR substring(full_name from '^\\s*(\\S*)') ILIKE :pattern ESCAPE '\\'
			ORDER BY home_city, id
			""", countQuery = """
			SELECT count(*) FROM customer
			WHERE home_city ILIKE :pattern ESCAPE '\\'
			   OR substring(full_name from '^\\s*(\\S*)') ILIKE :pattern ESCAPE '\\'
			""", nativeQuery = true)
	Page<Customer> search(String pattern, Pageable pageable);

}
