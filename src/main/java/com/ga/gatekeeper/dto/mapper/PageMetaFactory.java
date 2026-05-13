package com.ga.gatekeeper.dto.mapper;

import com.ga.gatekeeper.dto.response.PageMeta;
import org.springframework.data.domain.Page;

public final class PageMetaFactory {

    private PageMetaFactory() {
    }

    public static PageMeta from(Page<?> page) {
        Integer nextPage = page.hasNext() ? page.getNumber() + 2 : null;
        Integer prevPage = page.hasPrevious() ? page.getNumber() : null;

        return new PageMeta(
            page.getNumber() + 1,
            page.getSize(),
            page.getTotalElements(),
            page.getTotalPages(),
            nextPage,
            prevPage
        );
    }
}
