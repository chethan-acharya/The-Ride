package com.ride.trip;

import com.ride.exception.RouteMismatchException;
import com.ride.vehicle.CampusVehicle;

import java.util.ArrayList;
import java.util.List;

/**
 * Stores the 2D Distances[stop][stop] matrix for SMVITM Bantakal campus corridors
 * and implements the recursive multi-stop fare splitting algorithm.
 */
public final class RouteMatrix {

    public static final String[] STOPS = {
            "UDUPI_BUS_STAND",
            "MANIPAL_TIGER_CIRCLE",
            "KATAPADY_JN",
            "SHIRVA_CROSS",
            "BANTAKAL_GATE",
            "COLLEGE"
    };

    public static final String[] STOP_LABELS = {
            "Udupi Bus Stand",
            "Manipal Tiger Circle",
            "Katapady Junction",
            "Shirva Cross",
            "Bantakal Gate",
            "SMVITM College"
    };

    /**
     * 2D array Distances[stop][stop] in kilometers.
     * Symmetric matrix covering the main Udupi - Manipal - Katapady - Bantakal - SMVITM corridor.
     */
    public static final double[][] DISTANCES = {
            // UDUPI  MANIPAL  KATAPADY  SHIRVA  BANTAKAL  COLLEGE
            {  0.0,    5.2,     8.4,     10.8,    12.9,    14.6 }, // UDUPI_BUS_STAND
            {  5.2,    0.0,    11.5,     13.1,    14.8,    16.5 }, // MANIPAL_TIGER_CIRCLE
            {  8.4,   11.5,     0.0,      3.2,     5.1,     6.8 }, // KATAPADY_JN
            { 10.8,   13.1,     3.2,      0.0,     2.3,     4.0 }, // SHIRVA_CROSS
            { 12.9,   14.8,     5.1,      2.3,     0.0,     1.7 }, // BANTAKAL_GATE
            { 14.6,   16.5,     6.8,      4.0,     1.7,     0.0 }  // COLLEGE (SMVITM)
    };

    private RouteMatrix() {
    }

    public static int indexOfStop(String stopName) throws RouteMismatchException {
        if (stopName == null || stopName.isBlank()) {
            throw new RouteMismatchException("Stop name cannot be empty.");
        }
        String normalized = stopName.trim().toUpperCase();
        for (int i = 0; i < STOPS.length; i++) {
            if (STOPS[i].equals(normalized)) {
                return i;
            }
        }
        throw new RouteMismatchException(normalized, String.join(" -> ", STOPS));
    }

    public static String getDisplayName(String stopCode) {
        for (int i = 0; i < STOPS.length; i++) {
            if (STOPS[i].equalsIgnoreCase(stopCode)) {
                return STOP_LABELS[i];
            }
        }
        return stopCode;
    }

    public static double getDistanceKm(String fromStop, String toStop) throws RouteMismatchException {
        int i = indexOfStop(fromStop);
        int j = indexOfStop(toStop);
        return DISTANCES[i][j];
    }

    public static double getDistanceKm(int fromIndex, int toIndex) {
        return DISTANCES[fromIndex][toIndex];
    }

    /**
     * Checks whether a rider's requested [pickup -> drop] segment lies along [rideStart -> rideEnd].
     */
    public static boolean isSegmentCompatible(String rideStart, String rideEnd,
                                              String riderPickup, String riderDrop) throws RouteMismatchException {
        int rStart = indexOfStop(rideStart);
        int rEnd = indexOfStop(rideEnd);
        int pIdx = indexOfStop(riderPickup);
        int dIdx = indexOfStop(riderDrop);

        if (rStart == rEnd || pIdx == dIdx) {
            return false;
        }
        if (rStart < rEnd) {
            // Forward corridor toward COLLEGE
            return pIdx >= rStart && dIdx <= rEnd && pIdx < dIdx;
        } else {
            // Return corridor from COLLEGE toward UDUPI
            return pIdx <= rStart && dIdx >= rEnd && pIdx > dIdx;
        }
    }

    /**
     * Represents one recursive step in the multi-stop fare split breakdown.
     */
    public static final class RecursiveLegBreakdown {
        public final int depth;
        public final String fromStop;
        public final String toStop;
        public final double segmentKm;
        public final int ridersSharingSegment;
        public final double segmentCost;
        public final double perRiderShare;
        public final double cumulativePerRiderCost;

        public RecursiveLegBreakdown(int depth, String fromStop, String toStop, double segmentKm,
                                     int ridersSharingSegment, double segmentCost,
                                     double perRiderShare, double cumulativePerRiderCost) {
            this.depth = depth;
            this.fromStop = fromStop;
            this.toStop = toStop;
            this.segmentKm = segmentKm;
            this.ridersSharingSegment = ridersSharingSegment;
            this.segmentCost = segmentCost;
            this.perRiderShare = perRiderShare;
            this.cumulativePerRiderCost = cumulativePerRiderCost;
        }
    }

    /**
     * Recursive method: computes the total per-rider split cost across a sequence of stop indices,
     * factoring in how many riders are sharing each consecutive leg.
     *
     * @param stopIndices          Ordered stop indices along the journey
     * @param ridersPerLeg         Number of riders sharing leg [i -> i+1] (driver + pillion riders)
     * @param vehicle              CampusVehicle (uses dynamic dispatch calculateCostPerKm())
     * @param legIndex             Current recursion leg index (0-based)
     * @return Total per-rider fare across remaining legs from legIndex to end
     */
    public static double multiStopFareSplit(int[] stopIndices, int[] ridersPerLeg,
                                            CampusVehicle vehicle, int legIndex) {
        if (stopIndices == null || stopIndices.length < 2 || legIndex >= stopIndices.length - 1) {
            return 0.0; // Base case: destination reached
        }
        int from = stopIndices[legIndex];
        int to = stopIndices[legIndex + 1];
        double legKm = DISTANCES[from][to];
        int riders = (ridersPerLeg != null && legIndex < ridersPerLeg.length && ridersPerLeg[legIndex] > 0)
                ? ridersPerLeg[legIndex]
                : 2;

        double legCost = vehicle.calculateRideCost(legKm);
        double thisLegShare = Math.round((legCost / riders) * 100.0) / 100.0;

        // Recursive step for remaining stops
        double remainingShare = multiStopFareSplit(stopIndices, ridersPerLeg, vehicle, legIndex + 1);
        return Math.round((thisLegShare + remainingShare) * 100.0) / 100.0;
    }

    /**
     * Executes the same recursive multi-stop fare split while recording each recursion frame
     * for live UI and console step-by-step visualization.
     */
    public static List<RecursiveLegBreakdown> traceMultiStopFareSplit(int[] stopIndices, int[] ridersPerLeg,
                                                                      CampusVehicle vehicle) {
        List<RecursiveLegBreakdown> frames = new ArrayList<>();
        traceRecursiveHelper(stopIndices, ridersPerLeg, vehicle, 0, 0.0, frames);
        return frames;
    }

    private static double traceRecursiveHelper(int[] stopIndices, int[] ridersPerLeg,
                                               CampusVehicle vehicle, int legIndex,
                                               double runningTotal, List<RecursiveLegBreakdown> frames) {
        if (stopIndices == null || stopIndices.length < 2 || legIndex >= stopIndices.length - 1) {
            return runningTotal;
        }
        int from = stopIndices[legIndex];
        int to = stopIndices[legIndex + 1];
        double legKm = DISTANCES[from][to];
        int riders = (ridersPerLeg != null && legIndex < ridersPerLeg.length && ridersPerLeg[legIndex] > 0)
                ? ridersPerLeg[legIndex]
                : 2;

        double legCost = vehicle.calculateRideCost(legKm);
        double perRider = Math.round((legCost / riders) * 100.0) / 100.0;
        double cumulative = Math.round((runningTotal + perRider) * 100.0) / 100.0;

        frames.add(new RecursiveLegBreakdown(
                legIndex + 1,
                STOPS[from],
                STOPS[to],
                legKm,
                riders,
                legCost,
                perRider,
                cumulative
        ));
        return traceRecursiveHelper(stopIndices, ridersPerLeg, vehicle, legIndex + 1, cumulative, frames);
    }
}
