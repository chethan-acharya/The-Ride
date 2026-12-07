package com.ride.vehicle;

/**
 * Abstract base class (Level 1 of 3-level hierarchy) representing any campus vehicle
 * registered on the Bantakal Pillion Ride-Share network.
 */
public abstract class CampusVehicle implements Shareable {

    public static final double CAMPUS_BASE_MAINTENANCE_PER_KM = 0.40;
    public static final int DEFAULT_PILLION_CAPACITY = 1;

    private static int totalVehiclesCreated = 0;

    protected final String vehicleId;
    protected final String modelName;
    protected final String ownerName;
    protected int maxPillionSeats;
    protected int occupiedPillionSeats;

    /**
     * Primary constructor with full details.
     */
    public CampusVehicle(String vehicleId, String modelName, String ownerName, int maxPillionSeats) {
        this.vehicleId = vehicleId;
        this.modelName = modelName;
        this.ownerName = ownerName;
        this.maxPillionSeats = Math.max(1, maxPillionSeats);
        this.occupiedPillionSeats = 0;
        totalVehiclesCreated++;
    }

    /**
     * Overloaded constructor using default pillion capacity (1 pillion seat).
     */
    public CampusVehicle(String vehicleId, String modelName, String ownerName) {
        this(vehicleId, modelName, ownerName, DEFAULT_PILLION_CAPACITY);
    }

    /**
     * Overloaded constructor generating an auto-tagged vehicle ID.
     */
    public CampusVehicle(String modelName, String ownerName) {
        this("KA-20-R" + (1000 + totalVehiclesCreated + 1), modelName, ownerName, DEFAULT_PILLION_CAPACITY);
    }

    /**
     * Abstract method overridden across the 3-level hierarchy for dynamic method dispatch.
     */
    public abstract double calculateCostPerKm();

    /**
     * Returns CO2 emissions in grams per km (overridden by subclasses).
     */
    public abstract double getCo2GramsPerKm();

    public String getVehicleCategory() {
        return "CampusVehicle";
    }

    @Override
    public double calculateRideCost(double distanceKm) {
        // Dynamic method dispatch invokes the runtime subclass's calculateCostPerKm()
        return Math.round((distanceKm * calculateCostPerKm()) * 100.0) / 100.0;
    }

    @Override
    public boolean hasAvailableSeat() {
        return occupiedPillionSeats < maxPillionSeats;
    }

    public boolean occupySeat() {
        if (!hasAvailableSeat()) {
            return false;
        }
        occupiedPillionSeats++;
        return true;
    }

    public void releaseSeat() {
        if (occupiedPillionSeats > 0) {
            occupiedPillionSeats--;
        }
    }

    public static int getTotalVehiclesCreated() {
        return totalVehiclesCreated;
    }

    public String getVehicleId() {
        return vehicleId;
    }

    public String getModelName() {
        return modelName;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public int getMaxPillionSeats() {
        return maxPillionSeats;
    }

    public int getOccupiedPillionSeats() {
        return occupiedPillionSeats;
    }

    public int getRemainingSeats() {
        return maxPillionSeats - occupiedPillionSeats;
    }

    @Override
    public String toString() {
        return String.format("%s [%s | %s | Owner: %s | Cost/km: Rs.%.2f | Seats: %d/%d]",
                getVehicleCategory(), vehicleId, modelName, ownerName,
                calculateCostPerKm(), getRemainingSeats(), maxPillionSeats);
    }
}
