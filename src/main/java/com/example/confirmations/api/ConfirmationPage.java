package com.example.confirmations.api;

import com.example.confirmations.domain.Confirmation;
import org.springframework.data.domain.Page;

import java.util.List;

/**
 * One page of results. A record of our own, rather than Spring's Page object, so the JSON shape
 * is part of the documented API contract and can't change when Spring Data is upgraded.
 */
public record ConfirmationPage(
        List<ConfirmationResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    static ConfirmationPage from(Page<Confirmation> page) {
        return new ConfirmationPage(
                page.getContent().stream().map(ConfirmationResponse::from).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
