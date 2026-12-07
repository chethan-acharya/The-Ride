package com.ride.vehicle;

/**
 * Contract for any campus vehicle capable of sharing empty pillion seats
 * and splitting travel costs between riders.
 * Demonstrates JDK 9+ interface features: abstract, default, static, and private methods.
 */
public interface Shareable {

    double DEFAULT_PLATFORM_DISCOUNT = 0.05;

    /**
     * Calculates the total ride cost for a given distance in kilometers.
     */
    double calculateRideCost(double distanceKm);

    /**
     * Checks whether a pillion seat can still be shared.
     */
    boolean hasAvailableSeat();

    /**
     * Default method using a private helper to compute a rider's split share
     * after applying an optional promo code discount.
     */
    default double calculateSplitShare(double distanceKm, int totalRiders, String couponCode) {
        if (totalRiders <= 0) {
            throw new IllegalArgumentException("Total riders must be at least 1.");
        }
        double baseCost = calculateRideCost(distanceKm);
        double discountRate = resolveCouponDiscount(couponCode);
        double discountedCost = baseCost * (1.0 - discountRate);
        return roundCurrency(discountedCost / totalRiders);
    }

    /**
     * Static utility method to verify if a campus coupon code is recognized.
     */
    static boolean isValidCoupon(String couponCode) {
        if (couponCode == null || couponCode.isBlank()) {
            return false;
        }
        String normalized = couponCode.trim().toUpperCase();
        return normalized.equals("SMVITM20")
                || normalized.equals("ECORIDE")
                || normalized.equals("FIRSTPILLION");
    }

    /**
     * Static utility returning human-readable discount description.
     */
    static String describeCoupon(String couponCode) {
        if (!isValidCoupon(couponCode)) {
            return "No active coupon";
        }
        return switch (couponCode.trim().toUpperCase()) {
            case "SMVITM20" -> "20% Campus Student Discount";
            case "ECORIDE" -> "25% Green Commute Discount";
            case "FIRSTPILLION" -> "15% First Ride Discount";
            default -> "No active coupon";
        };
    }

    /**
     * Private interface helper (JDK 9+) to map coupon codes to discount percentages.
     */
    private double resolveCouponDiscount(String couponCode) {
        if (!isValidCoupon(couponCode)) {
            return 0.0;
        }
        return switch (couponCode.trim().toUpperCase()) {
            case "SMVITM20" -> 0.20;
            case "ECORIDE" -> 0.25;
            case "FIRSTPILLION" -> 0.15;
            default -> DEFAULT_PLATFORM_DISCOUNT;
        };
    }

    /**
     * Private interface helper (JDK 9+) for 2-decimal rupee rounding.
     */
    private double roundCurrency(double amount) {
        return Math.round(amount * 100.0) / 100.0;
    }
}
