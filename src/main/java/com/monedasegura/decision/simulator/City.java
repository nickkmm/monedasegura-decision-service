package com.monedasegura.decision.simulator;

import java.util.List;

/** A Colombian city the simulator uses as a home or as a far-away location. */
record City(String name, double latitude, double longitude) {

	static final List<City> ALL = List.of(new City("Bogotá", 4.7110, -74.0721),
			new City("Medellín", 6.2442, -75.5812), new City("Cali", 3.4516, -76.5320),
			new City("Barranquilla", 10.9685, -74.7813), new City("Cartagena", 10.3910, -75.4794),
			new City("Bucaramanga", 7.1193, -73.1227), new City("Pereira", 4.8133, -75.6961),
			new City("Cúcuta", 7.8939, -72.5078));

	private static final double EARTH_RADIUS_KM = 6371.0;

	/** The great-circle distance from this city to a point, as {@code km_from_home} measures it. */
	double km(double toLatitude, double toLongitude) {
		double dLat = Math.toRadians(toLatitude - latitude);
		double dLon = Math.toRadians(toLongitude - longitude);
		double a = Math.pow(Math.sin(dLat / 2), 2) + Math.cos(Math.toRadians(latitude))
				* Math.cos(Math.toRadians(toLatitude)) * Math.pow(Math.sin(dLon / 2), 2);
		return 2 * EARTH_RADIUS_KM * Math.asin(Math.min(1.0, Math.sqrt(a)));
	}

}
