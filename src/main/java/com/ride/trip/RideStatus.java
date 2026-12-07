package com.ride.trip;

import java.util.Arrays;

/**
 * Lifecycle state of a Campus Ride-Share offer.
 * Demonstrates enum values(), valueOf(), and formatted status parsing.
 */
public enum RideStatus {
    OPEN("Open for Pillion Riders", "#22c55e"),
    FULL("All Pillion Seats Filled", "#f59e0b"),
    ON_THE_WAY("Scooter En Route", "#38bdf8"),
    COMPLETED("Arrived at Destination", "#a855f7");

    private final String label;
    private final String badgeColorHex;

    RideStatus(String label, String badgeColorHex) {
        this.label = label;
        this.badgeColorHex = badgeColorHex;
    }

    public String getLabel() {
        return label;
    }

    public String getBadgeColorHex() {
        return badgeColorHex;
    }

    /**
     * Parses a status string safely using Enum.valueOf().
     */
    public static RideStatus parseStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("RideStatus cannot be blank.");
        }
        return RideStatus.valueOf(raw.trim().toUpperCase().replace(' ', '_'));
    }

    /**
     * Lists all enum states using Enum.values().
     */
    public static String listAllStatuses() {
        StringBuilder sb = new StringBuilder();
        RideStatus[] all = RideStatus.values();
        for (int i = 0; i < all.length; i++) {
            sb.append(all[i].name()).append(" (").append(all[i].getLabel()).append(")");
            if (i < all.length - 1) {
                sb.append(" | ");
            }
        }
        return sb.toString();
    }

    public static String[] getAllNames() {
        return Arrays.stream(RideStatus.values()).map(Enum::name).toArray(String[]::new);
    }
}
