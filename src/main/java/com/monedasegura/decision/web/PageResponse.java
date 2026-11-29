package com.monedasegura.decision.web;

import java.util.List;

/** A page of a list: the contract's {@code PageMeta} plus {@code items}. */
public record PageResponse<T>(int page, int size, long total, List<T> items) {
}
