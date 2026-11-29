package com.monedasegura.decision.simulator;

import java.math.BigDecimal;
import java.util.List;

/**
 * What a customer usually does, read from Postgres: the base of every generated event. {@code deviceFingerprint}
 * is null when the customer has never used a device.
 */
record CustomerHabits(BigDecimal averageAmount, List<String> categories, List<String> counterparties,
		double homeLatitude, double homeLongitude, String deviceFingerprint) {

}
