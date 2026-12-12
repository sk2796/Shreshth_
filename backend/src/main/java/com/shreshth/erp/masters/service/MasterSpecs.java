package com.shreshth.erp.masters.service;

import org.springframework.data.jpa.domain.Specification;

public final class MasterSpecs {

    private MasterSpecs() {
    }

    public static <T> Specification<T> codeAndNameSearch(String search, Boolean active) {
        Specification<T> spec = Specification.where((_, _, cb) -> cb.conjunction());
        if (search != null && !search.isBlank()) {
            String like = "%" + search.trim().toLowerCase() + "%";
            spec = spec.and((root, _, cb) -> cb.or(
                    cb.like(cb.lower(root.get("code")), like),
                    cb.like(cb.lower(root.get("name")), like)
            ));
        }
        if (active != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("active"), active));
        }
        return spec;
    }
}
