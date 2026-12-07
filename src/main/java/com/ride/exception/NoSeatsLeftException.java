package com.ride.exception;

/**
 * Custom checked exception thrown when a rider attempts to book a pillion seat
 * on a campus ride that has no remaining capacity.
 */
public class NoSeatsLeftException extends Exception {
    private final String rideId;
    private final int maxSeats;

    public NoSeatsLeftException(String rideId, int maxSeats) {
        super(String.format("No pillion seats left on ride [%s] (capacity: %d/%d).", rideId, maxSeats, maxSeats));
        this.rideId = rideId;
        this.maxSeats = maxSeats;
    }

    public NoSeatsLeftException(String message) {
        super(message);
        this.rideId = "UNKNOWN";
        this.maxSeats = 0;
    }

    public String getRideId() {
        return rideId;
    }

    public int getMaxSeats() {
        return maxSeats;
    }
}
