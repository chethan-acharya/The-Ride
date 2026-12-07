package com.ride.matching;

import com.ride.exception.NoSeatsLeftException;
import com.ride.exception.RouteMismatchException;
import com.ride.trip.RideOffer;
import com.ride.trip.RideStatus;
import com.ride.trip.RouteMatrix;
import com.ride.vehicle.CampusVehicle;
import com.ride.vehicle.ElectricScooter;
import com.ride.vehicle.Scooter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Core matching engine, concurrent thread arena coordinator, and Eco-Rider Leaderboard manager.
 */
public class RideMatcher {

    public static final class LeaderboardEntry {
        public final String studentName;
        public int ridesShared;
        public double rupeesSaved;
        public double co2SavedGrams;
        public int ecoPoints;

        public LeaderboardEntry(String studentName, int ridesShared, double rupeesSaved,
                                double co2SavedGrams, int ecoPoints) {
            this.studentName = studentName;
            this.ridesShared = ridesShared;
            this.rupeesSaved = rupeesSaved;
            this.co2SavedGrams = co2SavedGrams;
            this.ecoPoints = ecoPoints;
        }
    }

    private final List<RideOffer> rides = new ArrayList<>();
    private final Map<String, LeaderboardEntry> leaderboard = new LinkedHashMap<>();

    public RideMatcher() {
        seedCampusRides();
    }

    private void seedCampusRides() {
        try {
            Scooter activa = new Scooter("KA-20-EV-0512", "Honda Activa 6G", "Aarav Shetty", 1);
            ElectricScooter ather = new ElectricScooter("KA-20-EL-450X", "Ather 450X", "Diya Rao", 2, 92);
            ElectricScooter ola = new ElectricScooter("KA-20-EL-9901", "Ola S1 Pro", "Karthik Acharya", 1, 86);
            Scooter jupiter = new Scooter("KA-20-MJ-3318", "TVS Jupiter 125", "Meghana Bhat", 2, 102.50, 48.0);

            RideOffer r1 = new RideOffer("UDUPI_BUS_STAND->COLLEGE@08:30", activa);
            RideOffer r2 = new RideOffer("MANIPAL_TIGER_CIRCLE->COLLEGE@08:45", ather);
            RideOffer r3 = new RideOffer("KATAPADY_JN->COLLEGE@09:00", ola);
            RideOffer r4 = new RideOffer("UDUPI_BUS_STAND->COLLEGE@17:15", jupiter);

            // Seed initial bookings and leaderboard history
            rides.add(r1);
            rides.add(r2);
            rides.add(r3);
            rides.add(r4);

            recordLeaderboardCredit("Aarav Shetty", 3, 118.50, 420.0, false);
            recordLeaderboardCredit("Diya Rao", 5, 246.00, 1280.0, true);
            recordLeaderboardCredit("Karthik Acharya", 4, 184.00, 980.0, true);
            recordLeaderboardCredit("Meghana Bhat", 2, 74.00, 290.0, false);

            // Pre-book 1 seat on Ather so 1 seat remains open for live demo
            RideOffer.BookingReceipt seeded = r2.bookPillionSeat("Rohan Kini", "KATAPADY_JN", "COLLEGE", "ECORIDE");
            recordReceiptToLeaderboard(seeded, r2.getVehicle());
        } catch (NoSeatsLeftException | RouteMismatchException ignored) {
            // Seed data uses valid routes and capacities
        }
    }

    public synchronized RideOffer createRide(String formattedRoute, String vehicleType,
                                             String modelName, String ownerName,
                                             int pillionSeats, int batteryPercent)
            throws RouteMismatchException {
        CampusVehicle vehicle;
        if ("ELECTRIC".equalsIgnoreCase(vehicleType) || "ElectricScooter".equalsIgnoreCase(vehicleType)) {
            String reg = "KA-20-EL-" + (200 + CampusVehicle.getTotalVehiclesCreated());
            vehicle = new ElectricScooter(reg, modelName, ownerName, pillionSeats, batteryPercent);
        } else {
            String reg = "KA-20-SC-" + (500 + CampusVehicle.getTotalVehiclesCreated());
            vehicle = new Scooter(reg, modelName, ownerName, pillionSeats);
        }
        RideOffer offer = new RideOffer(formattedRoute, vehicle);
        rides.add(0, offer);
        recordLeaderboardCredit(ownerName, 1, 0.0, vehicle.getCo2GramsPerKm() == 0 ? 180.0 : 60.0,
                vehicle.getCo2GramsPerKm() == 0);
        return offer;
    }

    public synchronized RideOffer.BookingReceipt bookSeat(String rideId, String riderName,
                                                          String pickupStop, String dropStop,
                                                          String couponCode)
            throws NoSeatsLeftException, RouteMismatchException {
        RideOffer ride = findRideById(rideId);
        if (ride == null) {
            throw new RouteMismatchException("Ride ID '" + rideId + "' not found.");
        }
        RideOffer.BookingReceipt receipt = ride.bookPillionSeat(riderName, pickupStop, dropStop, couponCode);
        recordReceiptToLeaderboard(receipt, ride.getVehicle());
        return receipt;
    }

    public synchronized RideOffer advanceRideStatus(String rideId, String nextStatusRaw) {
        RideOffer ride = findRideById(rideId);
        if (ride == null) {
            throw new IllegalArgumentException("Ride not found: " + rideId);
        }
        RideStatus nextStatus = RideStatus.parseStatus(nextStatusRaw);
        ride.updateStatus(nextStatus);
        return ride;
    }

    /**
     * Runs a live concurrent race where multiple RiderRequestThreads compete for limited pillion seats
     * using synchronized monitor locks, wait()/notifyAll() gate release, and join().
     */
    public List<RiderRequestThread.RaceEvent> runConcurrencyRace(int availableSeats,
                                                                 boolean useElectric,
                                                                 List<String> riderNames)
            throws RouteMismatchException, InterruptedException {

        CampusVehicle raceVehicle = useElectric
                ? new ElectricScooter("KA-20-RACE-EV", "Ather 450 Apex", "ThreadHost", availableSeats, 95)
                : new Scooter("KA-20-RACE-SC", "Yamaha Fascino", "ThreadHost", availableSeats);

        RideOffer raceOffer = new RideOffer("UDUPI_BUS_STAND->COLLEGE@08:30", raceVehicle);
        // Hold dispatch gate briefly so all threads enter wait() before notifyAll() unleashes the race
        raceOffer.pauseDispatchGate();

        List<RiderRequestThread.RaceEvent> events = Collections.synchronizedList(new ArrayList<>());
        long t0 = System.currentTimeMillis();

        List<RiderRequestThread> threads = new ArrayList<>();
        for (int i = 0; i < riderNames.size(); i++) {
            String name = riderNames.get(i);
            // Make the last rider request a deliberately mismatched stop if 5+ riders, or same corridor
            String pickup = (i == riderNames.size() - 1 && riderNames.size() >= 5)
                    ? "COLLEGE"
                    : "UDUPI_BUS_STAND";
            String drop = (i == riderNames.size() - 1 && riderNames.size() >= 5)
                    ? "UDUPI_BUS_STAND"
                    : "COLLEGE";
            String coupon = (i % 2 == 0) ? "SMVITM20" : "ECORIDE";

            RiderRequestThread t = new RiderRequestThread(
                    raceOffer, name, pickup, drop, coupon, t0, events);
            threads.add(t);
            t.start();
        }

        // Small pause so worker threads reach wait(), then release gate via notifyAll()
        Thread.sleep(120);
        raceOffer.openDispatchGateAndNotify();

        for (RiderRequestThread t : threads) {
            t.join(); // M4 requirement: join() waits for every competing thread
            if (t.isBookedSuccessfully() && t.getReceipt() != null) {
                recordReceiptToLeaderboard(t.getReceipt(), raceVehicle);
            }
        }

        return events;
    }

    public synchronized RideOffer findRideById(String rideId) {
        for (RideOffer offer : rides) {
            if (offer.getRideId().equalsIgnoreCase(rideId)) {
                return offer;
            }
        }
        return null;
    }

    public synchronized List<RideOffer> getAllRides() {
        return new ArrayList<>(rides);
    }

    public synchronized List<RideOffer> filterByStatus(RideStatus status) {
        List<RideOffer> result = new ArrayList<>();
        for (RideOffer offer : rides) {
            if (offer.getStatus() == status) {
                result.add(offer);
            }
        }
        return result;
    }

    private synchronized void recordReceiptToLeaderboard(RideOffer.BookingReceipt receipt, CampusVehicle vehicle) {
        double co2Saved = vehicle.getCo2GramsPerKm() == 0.0
                ? receipt.getLegDistanceKm() * 42.0
                : receipt.getLegDistanceKm() * 21.0;
        recordLeaderboardCredit(receipt.getRiderName(), 1, receipt.getSoloCostSaved(),
                co2Saved, vehicle.getCo2GramsPerKm() == 0.0);
    }

    private synchronized void recordLeaderboardCredit(String name, int ridesDelta, double savedRs,
                                                      double co2Grams, boolean isEv) {
        String key = name.trim();
        LeaderboardEntry existing = leaderboard.get(key);
        int bonus = isEv ? 30 * ridesDelta : 15 * ridesDelta;
        if (existing == null) {
            existing = new LeaderboardEntry(key, ridesDelta,
                    Math.round(savedRs * 100.0) / 100.0,
                    Math.round(co2Grams * 10.0) / 10.0,
                    bonus + (int) Math.round(savedRs));
            leaderboard.put(key, existing);
        } else {
            existing.ridesShared += ridesDelta;
            existing.rupeesSaved = Math.round((existing.rupeesSaved + savedRs) * 100.0) / 100.0;
            existing.co2SavedGrams = Math.round((existing.co2SavedGrams + co2Grams) * 10.0) / 10.0;
            existing.ecoPoints += bonus + (int) Math.round(savedRs);
        }
    }

    public synchronized List<LeaderboardEntry> getLeaderboardRanked() {
        List<LeaderboardEntry> list = new ArrayList<>(leaderboard.values());
        list.sort(Comparator.comparingInt((LeaderboardEntry e) -> e.ecoPoints).reversed());
        return list;
    }

    public double[][] getDistanceMatrixSnapshot() {
        return RouteMatrix.DISTANCES;
    }
}
