package com.ride.exception;

/**
 * Custom checked exception thrown when a rider's requested pickup/drop stop
 * does not exist or does not align with the ride's route direction.
 */
public class RouteMismatchException extends Exception {
    private final String requestedRoute;
    private final String rideRoute;

    public RouteMismatchException(String requestedRoute, String rideRoute) {
        super(String.format("Route mismatch: requested [%s] is incompatible with ride route [%s].",
                requestedRoute, rideRoute));
        this.requestedRoute = requestedRoute;
        this.rideRoute = rideRoute;
    }

    public RouteMismatchException(String message) {
        super(message);
        this.requestedRoute = "INVALID";
        this.rideRoute = "UNKNOWN";
    }

    public String getRequestedRoute() {
        return requestedRoute;
    }

    public String getRideRoute() {
        return rideIdSafe(rideRoute);
    }

    private static String rideIdSafe(String value) {
        return value == null ? "UNKNOWN" : value;
    }
}
