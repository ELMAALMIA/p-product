package com.eTrust.product.event;

/**
 * Who triggered an event.
 *
 * @param email null when the token has no email claim
 */
public record EventUser(String name, String email) {}
