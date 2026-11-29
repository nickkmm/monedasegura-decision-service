package com.monedasegura.decision.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * The contract's {@code page} and {@code size} query parameters. Bind it as a {@code @Valid} controller parameter:
 * out-of-range values return 400 with an error naming the parameter.
 */
public record PageParams(@Min(0) Integer page, @Min(1) @Max(100) Integer size) {

	public static final int DEFAULT_PAGE = 0;

	public static final int DEFAULT_SIZE = 20;

	public PageParams {
		page = (page != null) ? page : DEFAULT_PAGE;
		size = (size != null) ? size : DEFAULT_SIZE;
	}

	public Pageable toPageable() {
		return PageRequest.of(page, size);
	}

}
