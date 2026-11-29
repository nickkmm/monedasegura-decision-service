package com.monedasegura.decision.customer;

import com.monedasegura.decision.web.PageParams;
import com.monedasegura.decision.web.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CustomerController {

	private final CustomerRepository customers;

	public CustomerController(CustomerRepository customers) {
		this.customers = customers;
	}

	// The simulator picker: q matches the home city or the first word of the name, never the document.
	@GetMapping("/customers")
	@PreAuthorize("hasAuthority('SIMULATOR_RUN')")
	public PageResponse<CustomerResponse> list(@RequestParam(required = false) String q, @Valid PageParams page) {
		Page<Customer> found = (q == null || q.isBlank())
				? customers.findAll(PageRequest.of(page.page(), page.size(), Sort.by("homeCity", "id")))
				: customers.search("%" + escapeLike(q.trim()) + "%", page.toPageable());
		return new PageResponse<>(page.page(), page.size(), found.getTotalElements(),
				found.getContent().stream().map(CustomerMasker::mask).toList());
	}

	private static String escapeLike(String value) {
		return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

}
