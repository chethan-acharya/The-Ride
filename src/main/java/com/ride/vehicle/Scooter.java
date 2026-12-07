package com.ride.vehicle;

/**
 * Level 2 of 3-level hierarchy: Petrol Scooter extending CampusVehicle.
 * Overrides calculateCostPerKm() using real-world petrol price and mileage.
 */
public class Scooter extends CampusVehicle {

    public static final double DEFAULT_PETROL_PRICE_PER_LITRE = 102.50;
    public static final double DEFAULT_MILEAGE_KM_PER_LITRE = 45.0;

    protected double petrolPricePerLitre;
    protected double mileageKmPerLitre;

    /**
     * Full overloaded constructor specifying fuel cost and mileage.
     */
    public Scooter(String vehicleId, String modelName, String ownerName,
                   int maxPillionSeats, double petrolPricePerLitre, double mileageKmPerLitre) {
        super(vehicleId, modelName, ownerName, maxPillionSeats);
        this.petrolPricePerLitre = petrolPricePerLitre;
        this.mileageKmPerLitre = mileageKmPerLitre > 0 ? mileageKmPerLitre : DEFAULT_MILEAGE_KM_PER_LITRE;
    }

    /**
     * Overloaded constructor using standard Udupi petrol tariff and mileage.
     */
    public Scooter(String vehicleId, String modelName, String ownerName, int maxPillionSeats) {
        this(vehicleId, modelName, ownerName, maxPillionSeats,
                DEFAULT_PETROL_PRICE_PER_LITRE, DEFAULT_MILEAGE_KM_PER_LITRE);
    }

    /**
     * Overloaded constructor with default single pillion seat.
     */
    public Scooter(String modelName, String ownerName) {
        super(modelName, ownerName);
        this.petrolPricePerLitre = DEFAULT_PETROL_PRICE_PER_LITRE;
        this.mileageKmPerLitre = DEFAULT_MILEAGE_KM_PER_LITRE;
    }

    @Override
    public double calculateCostPerKm() {
        double fuelCost = petrolPricePerLitre / mileageKmPerLitre;
        return Math.round((fuelCost + CAMPUS_BASE_MAINTENANCE_PER_KM) * 100.0) / 100.0;
    }

    @Override
    public double getCo2GramsPerKm() {
        return 42.0; // Typical 110-125cc petrol scooter CO2 footprint
    }

    @Override
    public String getVehicleCategory() {
        return "Scooter";
    }

    public double getPetrolPricePerLitre() {
        return petrolPricePerLitre;
    }

    public double getMileageKmPerLitre() {
        return mileageKmPerLitre;
    }
}
