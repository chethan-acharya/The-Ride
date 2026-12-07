package com.ride.app;

import com.ride.exception.NoSeatsLeftException;
import com.ride.exception.RouteMismatchException;
import com.ride.matching.RideMatcher;
import com.ride.matching.RiderRequestThread;
import com.ride.trip.RideOffer;
import com.ride.trip.RideStatus;
import com.ride.trip.RouteMatrix;
import com.ride.vehicle.CampusVehicle;
import com.ride.vehicle.ElectricScooter;
import com.ride.vehicle.Scooter;
import com.ride.vehicle.Shareable;

import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

/**
 * Interactive Console Application for SMVITM Team 05 | Campus Ride-Share (The Ride).
 * Features colorful ANSI output, switch-driven menu, live demos of all M1-M5 requirements,
 * and Eco-Rider Leaderboard + Coupon Codes.
 */
public class CampusRideConsoleApp {

    private static final String RESET = "\u001B[0m";
    private static final String CYAN = "\u001B[36m";
    private static final String GREEN = "\u001B[32m";
    private static final String YELLOW = "\u001B[33m";
    private static final String RED = "\u001B[31m";
    private static final String PURPLE = "\u001B[35m";
    private static final String BOLD = "\u001B[1m";

    public static void main(String[] args) {
        RideMatcher matcher = new RideMatcher();
        Scanner scanner = new Scanner(System.in);

        printBanner();
        boolean running = true;

        while (running) {
            printMenu();
            System.out.print(CYAN + "Select option [1-9]: " + RESET);
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1" -> listRides(matcher);
                case "2" -> postNewRide(matcher, scanner);
                case "3" -> bookPillionSeat(matcher, scanner);
                case "4" -> demonstrateDynamicDispatch();
                case "5" -> demonstrateRecursiveFareSplit();
                case "6" -> runConcurrencyRaceDemo(matcher);
                case "7" -> inspectStatusEnumAndMatrix(matcher, scanner);
                case "8" -> showLeaderboard(matcher);
                case "9" -> {
                    System.out.println(GREEN + "Thanks for riding with The Ride SMVITM!" + RESET);
                    running = false;
                }
                default -> System.out.println(RED + "Invalid menu option. Choose 1-9." + RESET);
            }
        }
    }

    private static void printBanner() {
        System.out.println(PURPLE + BOLD);
        System.out.println("==================================================================");
        System.out.println("    THE RIDE | SMVITM BANTAKAL CAMPUS RIDE-SHARE (TEAM 05)      ");
        System.out.println("   25CSIP320 OOP with Java | Share Pillion Seats & Split Fuel     ");
        System.out.println("==================================================================" + RESET);
    }

    private static void printMenu() {
        System.out.println();
        System.out.println(BOLD + "--- MAIN MENU (switch) ---" + RESET);
        System.out.println("1. View Live Campus Rides & Bookings");
        System.out.println("2. Post a Ride (Format: UDUPI_BUS_STAND->COLLEGE@08:30)");
        System.out.println("3. Book Pillion Seat (with Coupon Codes: SMVITM20 / ECORIDE)");
        System.out.println("4. Dynamic Method Dispatch Demo (CampusVehicle -> Scooter -> ElectricScooter)");
        System.out.println("5. Recursive Multi-Stop Fare Split Demo (2D Distances Matrix)");
        System.out.println("6. Run RiderRequestThread Concurrency Race (synchronized + wait/notify + join)");
        System.out.println("7. Advance RideStatus (Enum values/valueOf) & View 2D Distances Matrix");
        System.out.println("8. Eco-Rider Leaderboard (Bonus Feature)");
        System.out.println("9. Exit");
    }

    private static void listRides(RideMatcher matcher) {
        System.out.println(CYAN + "\nActive Rides (Total Vehicles Created: "
                + CampusVehicle.getTotalVehiclesCreated() + "):" + RESET);
        for (RideOffer offer : matcher.getAllRides()) {
            System.out.println(BOLD + offer.getRideId() + RESET + " | "
                    + offer.getFormattedRouteSpec() + " | "
                    + String.format("%.1f km", offer.getTotalDistanceKm()) + " | "
                    + YELLOW + offer.getStatus() + RESET + " | "
                    + offer.getVehicle());
            for (RideOffer.BookingReceipt r : offer.getBookings()) {
                System.out.println("   " + GREEN + "-> " + r + RESET);
            }
        }
    }

    private static void postNewRide(RideMatcher matcher, Scanner scanner) {
        try {
            System.out.print("Enter route [default UDUPI_BUS_STAND->COLLEGE@08:30]: ");
            String route = scanner.nextLine().trim();
            if (route.isBlank()) {
                route = "UDUPI_BUS_STAND->COLLEGE@08:30";
            }
            System.out.print("Vehicle type (1=Scooter, 2=ElectricScooter): ");
            String typeChoice = scanner.nextLine().trim();
            String type = "2".equals(typeChoice) ? "ElectricScooter" : "Scooter";

            System.out.print("Vehicle model [e.g. Ather 450X / Activa 6G]: ");
            String model = scanner.nextLine().trim();
            if (model.isBlank()) {
                model = "2".equals(typeChoice) ? "Ather 450X" : "Honda Activa 6G";
            }
            System.out.print("Rider/Owner name: ");
            String owner = scanner.nextLine().trim();
            if (owner.isBlank()) {
                owner = "SMVITM Rider";
            }
            RideOffer created = matcher.createRide(route, type, model, owner, 1, 90);
            System.out.println(GREEN + "Created: " + created.getRideId() + " -> "
                    + created.getFormattedRouteSpec() + RESET);
        } catch (RouteMismatchException e) {
            System.out.println(RED + "Route Error: " + e.getMessage() + RESET);
        }
    }

    private static void bookPillionSeat(RideMatcher matcher, Scanner scanner) {
        listRides(matcher);
        try {
            System.out.print("Enter Ride ID (e.g. RIDE-101): ");
            String rideId = scanner.nextLine().trim();
            System.out.print("Your Name: ");
            String name = scanner.nextLine().trim();
            System.out.print("Pickup Stop (e.g. UDUPI_BUS_STAND / KATAPADY_JN): ");
            String pickup = scanner.nextLine().trim();
            System.out.print("Drop Stop (e.g. COLLEGE): ");
            String drop = scanner.nextLine().trim();
            System.out.print("Coupon Code (SMVITM20 / ECORIDE / FIRSTPILLION or blank): ");
            String coupon = scanner.nextLine().trim();

            RideOffer.BookingReceipt receipt = matcher.bookSeat(rideId, name, pickup, drop, coupon);
            System.out.println(GREEN + "Booking Confirmed! " + receipt + RESET);
            if (Shareable.isValidCoupon(coupon)) {
                System.out.println(CYAN + "Applied: " + Shareable.describeCoupon(coupon) + RESET);
            }
        } catch (NoSeatsLeftException | RouteMismatchException e) {
            System.out.println(RED + "Booking Failed (" + e.getClass().getSimpleName() + "): "
                    + e.getMessage() + RESET);
        } finally {
            System.out.println(YELLOW + "[finally] Booking transaction finalized." + RESET);
        }
    }

    private static void demonstrateDynamicDispatch() {
        CampusVehicle petrol = new Scooter("KA-20-DEMO-1", "Honda Activa 6G", "DemoRider", 1);
        CampusVehicle electric = new ElectricScooter("KA-20-DEMO-2", "Ather 450X", "EcoRider", 1, 95);

        CampusVehicle[] fleet = {petrol, electric};
        System.out.println(CYAN + "\nDynamic Method Dispatch (CampusVehicle -> Scooter -> ElectricScooter):" + RESET);
        for (CampusVehicle v : fleet) {
            System.out.printf("  %s -> calculateCostPerKm() = Rs.%.2f/km | 14.6km split(2, SMVITM20) = Rs.%.2f%n",
                    v.getVehicleCategory(), v.calculateCostPerKm(),
                    v.calculateSplitShare(14.6, 2, "SMVITM20"));
        }
    }

    private static void demonstrateRecursiveFareSplit() {
        int[] stops = {0, 2, 4, 5}; // UDUPI_BUS_STAND -> KATAPADY_JN -> BANTAKAL_GATE -> COLLEGE
        int[] ridersPerLeg = {2, 3, 3};
        CampusVehicle scooter = new Scooter("Activa 6G", "Aarav");

        System.out.println(CYAN + "\nRecursive Multi-Stop Fare Split:" + RESET);
        List<RouteMatrix.RecursiveLegBreakdown> frames =
                RouteMatrix.traceMultiStopFareSplit(stops, ridersPerLeg, scooter);
        for (RouteMatrix.RecursiveLegBreakdown f : frames) {
            System.out.printf("  Depth %d: %s -> %s (%.1f km, %d riders) | Leg Rs.%.2f | Share Rs.%.2f | Running Rs.%.2f%n",
                    f.depth, f.fromStop, f.toStop, f.segmentKm, f.ridersSharingSegment,
                    f.segmentCost, f.perRiderShare, f.cumulativePerRiderCost);
        }
        double total = RouteMatrix.multiStopFareSplit(stops, ridersPerLeg, scooter, 0);
        System.out.println(GREEN + "  Recursive Total Per-Rider Split: Rs." + String.format("%.2f", total) + RESET);
    }

    private static void runConcurrencyRaceDemo(RideMatcher matcher) {
        System.out.println(CYAN + "\nLaunching 5 RiderRequestThreads competing for 2 seats..." + RESET);
        try {
            List<RiderRequestThread.RaceEvent> events = matcher.runConcurrencyRace(
                    2, true, Arrays.asList("Ananya", "Rohan", "Kiran", "Diya", "Vikram"));
            for (RiderRequestThread.RaceEvent ev : events) {
                String color = "BOOKED".equals(ev.status) ? GREEN
                        : ("NO_SEATS".equals(ev.status) || "ROUTE_MISMATCH".equals(ev.status) ? RED : YELLOW);
                System.out.printf("  [%3dms] %-22s | %s%-14s%s | %s%n",
                        ev.elapsedMs, ev.threadName, color, ev.status, RESET, ev.message);
            }
        } catch (Exception e) {
            System.out.println(RED + "Race error: " + e.getMessage() + RESET);
        }
    }

    private static void inspectStatusEnumAndMatrix(RideMatcher matcher, Scanner scanner) {
        System.out.println(CYAN + "\nEnum RideStatus.values(): " + RideStatus.listAllStatuses() + RESET);
        System.out.println("\n2D Distances[stop][stop] Matrix (km):");
        double[][] m = matcher.getDistanceMatrixSnapshot();
        for (int i = 0; i < RouteMatrix.STOPS.length; i++) {
            System.out.printf("%-22s: ", RouteMatrix.STOPS[i]);
            for (int j = 0; j < m[i].length; j++) {
                System.out.printf("%5.1f ", m[i][j]);
            }
            System.out.println();
        }
        System.out.print("\nAdvance a ride status? Enter Ride ID (or Enter to skip): ");
        String id = scanner.nextLine().trim();
        if (!id.isBlank()) {
            System.out.print("New Status (OPEN / FULL / ON_THE_WAY / COMPLETED): ");
            String st = scanner.nextLine().trim();
            try {
                RideOffer updated = matcher.advanceRideStatus(id, st);
                System.out.println(GREEN + "Updated " + updated.getRideId() + " to " + updated.getStatus() + RESET);
            } catch (IllegalArgumentException e) {
                System.out.println(RED + e.getMessage() + RESET);
            }
        }
    }

    private static void showLeaderboard(RideMatcher matcher) {
        System.out.println(PURPLE + "\n=== SMVITM ECO-RIDER LEADERBOARD ===" + RESET);
        int rank = 1;
        for (RideMatcher.LeaderboardEntry e : matcher.getLeaderboardRanked()) {
            System.out.printf("  #%d %-18s | Rides: %2d | Saved: Rs.%6.2f | CO2 Offset: %6.1fg | EcoPts: %d%n",
                    rank++, e.studentName, e.ridesShared, e.rupeesSaved, e.co2SavedGrams, e.ecoPoints);
        }
    }
}
