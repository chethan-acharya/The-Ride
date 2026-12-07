package com.ride;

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
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 6 JUnit 5 unit tests covering M1-M5 OOP requirements for Team 05 | Campus Ride-Share.
 */
public class CampusRideTest {

    @Test
    public void testThreeLevelHierarchyAndDynamicMethodDispatch() {
        CampusVehicle petrolScooter = new Scooter("KA-20-T1", "Activa 6G", "Aarav", 1);
        CampusVehicle electricScooter = new ElectricScooter("KA-20-T2", "Ather 450X", "Diya", 2, 90);

        assertTrue(petrolScooter instanceof CampusVehicle);
        assertTrue(electricScooter instanceof Scooter);
        assertTrue(electricScooter instanceof CampusVehicle);

        double petrolPerKm = petrolScooter.calculateCostPerKm();
        double electricPerKm = electricScooter.calculateCostPerKm();

        assertTrue(petrolPerKm > electricPerKm,
                "ElectricScooter override must produce lower per-km cost than petrol Scooter");
        assertTrue(CampusVehicle.getTotalVehiclesCreated() >= 2,
                "Static vehicle counter must increment on constructor calls");
    }

    @Test
    public void testShareableInterfaceDefaultStaticAndPrivateMethods() {
        assertTrue(Shareable.isValidCoupon("SMVITM20"));
        assertTrue(Shareable.isValidCoupon("ecoride"));
        assertFalse(Shareable.isValidCoupon("INVALID_CODE"));

        Scooter scooter = new Scooter("KA-20-T3", "Jupiter 125", "Kiran", 1);
        double regularShare = scooter.calculateSplitShare(10.0, 2, "");
        double discountedShare = scooter.calculateSplitShare(10.0, 2, "SMVITM20");

        assertTrue(discountedShare < regularShare,
                "Default calculateSplitShare using private resolveCouponDiscount must reduce fare");
    }

    @Test
    public void testTwoDimensionalMatrixAndRecursiveMultiStopFareSplit() throws RouteMismatchException {
        double distUdupiToCollege = RouteMatrix.getDistanceKm("UDUPI_BUS_STAND", "COLLEGE");
        assertEquals(14.6, distUdupiToCollege, 0.01);
        assertEquals(RouteMatrix.DISTANCES[0][5], RouteMatrix.DISTANCES[5][0], 0.001);

        int[] stops = {0, 2, 4, 5}; // UDUPI -> KATAPADY -> BANTAKAL -> COLLEGE
        int[] ridersPerLeg = {2, 3, 3};
        CampusVehicle ev = new ElectricScooter("KA-20-T4", "Ola S1", "Meghana", 2, 85);

        double recursiveFare = RouteMatrix.multiStopFareSplit(stops, ridersPerLeg, ev, 0);
        List<RouteMatrix.RecursiveLegBreakdown> trace =
                RouteMatrix.traceMultiStopFareSplit(stops, ridersPerLeg, ev);

        assertEquals(3, trace.size());
        assertEquals(trace.get(trace.size() - 1).cumulativePerRiderCost, recursiveFare, 0.02);
    }

    @Test
    public void testStringParsingWrappersAndRideStatusEnum() throws RouteMismatchException {
        RideOffer.ParsedRouteInput parsed = RideOffer.parseRideInput("UDUPI_BUS_STAND->COLLEGE@08:30");
        assertEquals("UDUPI_BUS_STAND", parsed.originStop);
        assertEquals("COLLEGE", parsed.destinationStop);
        assertEquals("08:30", parsed.departureTime);

        RideStatus[] allStatuses = RideStatus.values();
        assertEquals(4, allStatuses.length);
        assertEquals(RideStatus.ON_THE_WAY, RideStatus.valueOf("ON_THE_WAY"));
        assertEquals(RideStatus.COMPLETED, RideStatus.parseStatus("completed"));
    }

    @Test
    public void testCustomExceptionsNoSeatsLeftAndRouteMismatch() throws RouteMismatchException, NoSeatsLeftException {
        Scooter singleSeatScooter = new Scooter("KA-20-T5", "Access 125", "Rohan", 1);
        RideOffer offer = new RideOffer("UDUPI_BUS_STAND->COLLEGE@08:30", singleSeatScooter);

        // First booking succeeds and fills capacity
        RideOffer.BookingReceipt receipt = offer.bookPillionSeat("Ananya", "UDUPI_BUS_STAND", "COLLEGE", "FIRSTPILLION");
        assertEquals(Integer.valueOf(1), receipt.getSeatNumber());
        assertEquals(RideStatus.FULL, offer.getStatus());

        // Second booking must throw NoSeatsLeftException
        assertThrows(NoSeatsLeftException.class, () ->
                offer.bookPillionSeat("Vikram", "UDUPI_BUS_STAND", "COLLEGE", ""));

        // Wrong direction / unknown stop throws RouteMismatchException
        Scooter openScooter = new Scooter("KA-20-T6", "Activa", "Suresh", 2);
        RideOffer openOffer = new RideOffer("UDUPI_BUS_STAND->COLLEGE@09:15", openScooter);
        assertThrows(RouteMismatchException.class, () ->
                openOffer.bookPillionSeat("Sneha", "COLLEGE", "UDUPI_BUS_STAND", ""));
    }

    @Test
    public void testConcurrentRiderRequestThreadsSynchronizationAndJoin()
            throws RouteMismatchException, InterruptedException {
        RideMatcher matcher = new RideMatcher();
        List<String> competitors = Arrays.asList("Ananya", "Rohan", "Kiran", "Diya");
        List<RiderRequestThread.RaceEvent> events = matcher.runConcurrencyRace(2, true, competitors);

        long bookedCount = events.stream().filter(e -> "BOOKED".equals(e.status)).count();
        long noSeatsCount = events.stream().filter(e -> "NO_SEATS".equals(e.status)).count();

        assertEquals(2L, bookedCount, "Exactly 2 seats should be booked under synchronized thread contention");
        assertEquals(2L, noSeatsCount, "Remaining 2 threads must receive NoSeatsLeftException");
    }
}
