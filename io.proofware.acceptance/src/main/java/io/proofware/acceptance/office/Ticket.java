package io.proofware.acceptance.office;

/**
 * A ticket for one seat.
 *
 * @param seat the seat
 * @param guest the guest who holds the ticket
 */
public record Ticket(String seat, String guest) {}
