package com.ride.vehicle;

/**
 * Level 3 of 3-level hierarchy: ElectricScooter extending Scooter.
 * Overrides calculateCostPerKm() with EV battery consumption & zero tailpipe emissions.
 */
public class ElectricScooter extends Scooter {

    public static final double DEFAULT_ELECTRICITY_TARIFF_PER_KWH = 6.80;
    public static final double DEFAULT_KWH_PER_KM = 0.035;
    public static final double BATTERY_WEAR_PER_KM = 0.25;

    private final double kwhPerKm;
    private final double electricityTariffPerKwh;
    private int batteryPercent;

    /**
     * Full overloaded constructor for an ElectricScooter.
     */
    public ElectricScooter(String vehicleId, String modelName, String ownerName,
                           int maxPillionSeats, int batteryPercent,
                           double kwhPerKm, double electricityTariffPerKwh) {
        super(vehicleId, modelName, ownerName, maxPillionSeats, 0.0, 1.0);
        this.batteryPercent = Math.max(5, Math.min(100, batteryPercent));
        this.kwhPerKm = kwhPerKm > 0 ? kwhPerKm : DEFAULT_KWH_PER_KM;
        this.electricityTariffPerKwh = electricityTariffPerKwh > 0
                ? electricityTariffPerKwh
                : DEFAULT_ELECTRICITY_TARIFF_PER_KWH;
    }

    /**
     * Overloaded constructor with battery percentage and standard Udupi EV tariff.
     */
    public ElectricScooter(String vehicleId, String modelName, String ownerName,
                           int maxPillionSeats, int batteryPercent) {
        this(vehicleId, modelName, ownerName, maxPillionSeats, batteryPercent,
                DEFAULT_KWH_PER_KM, DEFAULT_ELECTRICITY_TARIFF_PER_KWH);
    }

    /**
     * Overloaded constructor assuming 90% battery and 1 pillion seat.
     */
    public ElectricScooter(String modelName, String ownerName) {
        this("KA-20-EV" + (100 + getTotalVehiclesCreated() + 1),
                modelName, ownerName, DEFAULT_PILLION_CAPACITY, 90,
                DEFAULT_KWH_PER_KM, DEFAULT_ELECTRICITY_TARIFF_PER_KWH);
    }

    @Override
    public double calculateCostPerKm() {
        double energyCost = kwhPerKm * electricityTariffPerKwh;
        return Math.round((energyCost + BATTERY_WEAR_PER_KM) * 100.0) / 100.0;
    }

    @Override
    public double getCo2GramsPerKm() {
        return 0.0; // Zero tailpipe emissions
    }

    @Override
    public String getVehicleCategory() {
        return "ElectricScooter";
    }

    public int getBatteryPercent() {
        return batteryPercent;
    }

    public void setBatteryPercent(int batteryPercent) {
        this.batteryPercent = Math.max(0, Math.min(100, batteryPercent));
    }
}
