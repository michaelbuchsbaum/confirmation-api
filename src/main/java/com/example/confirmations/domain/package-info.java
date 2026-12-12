/**
 * Domain and persistence.
 *
 * TODO (Week 1, Tuesday):
 *  - Confirmation: a JPA @Entity with the fields in "Data model" (UUID id, tradeRef, counterparty,
 *    tradeDate, valueDate, currencyPair, side, notional and rate as BigDecimal, settlementAccount,
 *    status, createdAt, updatedAt, and a @Version field for optimistic locking).
 *  - Side and ConfirmationStatus enums.
 *  - ConfirmationRepository extends JpaRepository&lt;Confirmation, UUID&gt;, with finder methods that
 *    always filter by counterparty (Week 2, Thursday).
 */
package com.example.confirmations.domain;
