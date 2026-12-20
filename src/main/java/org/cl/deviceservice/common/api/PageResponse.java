package org.cl.deviceservice.common.api;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

@Schema(description = "A page of results")
public record PageResponse<T>(
		@Schema(description = "Items on this page")
		List<T> content,

		@Schema(description = "Zero-based page number", example = "0")
		int page,

		@Schema(description = "Requested page size", example = "20")
		int size,

		@Schema(description = "Total number of items across all pages", example = "42")
		long totalElements,

		@Schema(description = "Total number of pages", example = "3")
		int totalPages) {

	public static <S, T> PageResponse<T> from(Page<S> page, Function<? super S, ? extends T> mapper) {
		return new PageResponse<>(
				page.getContent().stream().<T>map(mapper).toList(),
				page.getNumber(),
				page.getSize(),
				page.getTotalElements(),
				page.getTotalPages());
	}
}
