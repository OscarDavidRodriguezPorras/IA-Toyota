package com.toyota.diagnostico.application.support;

import com.toyota.diagnostico.application.exception.InvalidRequestException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;

public final class Paging {

    public static final int MAX_SIZE = 100;

    private Paging() {
    }

    /** Solo se permite ordenar por campos de una lista blanca; el tamaño de página está acotado. */
    public static Pageable of(int page, int size, String sortBy, String direction,
                              Set<String> allowedSortFields, String defaultSortField) {
        String field = defaultSortField;
        if (sortBy != null && !sortBy.isBlank()) {
            if (!allowedSortFields.contains(sortBy)) {
                throw new InvalidRequestException("Campo de ordenamiento no permitido: " + sortBy);
            }
            field = sortBy;
        }
        Sort.Direction dir = "desc".equalsIgnoreCase(direction) ? Sort.Direction.DESC : Sort.Direction.ASC;
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_SIZE), Sort.by(dir, field));
    }
}
