package com.ride.trip;

import com.ride.exception.NoSeatsLeftException;
import com.ride.exception.RouteMismatchException;
import com.ride.vehicle.CampusVehicle;
import com.ride.vehicle.Shareable;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents a live campus ride-share offer with synchronized pillion seat allocation,
 * route string parsing ("UDUPI_BUS_STAND->COLLEGE@08:30"), Wrapper classes, and an inner class BookingReceipt.
 */
public class RideOffer {

    private static int nextRideNumber = 101;

    private final String rideId;
    private final String originStop;
    private final String destinationStop;
    private final String departureTime;
    private final CampusVehicle vehicle;
    private final Double totalDistanceKm; // Wrapper class Double
    private final List<BookingReceipt> bookings = new ArrayList<>();
    private RideStatus status;
    private boolean dispatchGateOpen = true; // Used with wait()/notifyAll()

    /**
     * Inner class representing an individual rider's confirmed pillion seat receipt.
     */
    public class BookingReceipt {
        private final String receiptId;
        private final String riderName;
        private final String pickupStop;
        private final String dropStop;
        private final Double legDistanceKm;
        private final Double farePaid;
        private final Double soloCostSaved;
        private final String couponUsed;
        private final Integer seatNumber; // Wrapper class Integer
        private final Boolean ecoBoostApplied; // Wrapper class Boolean
        private final String bookedAt;

        public BookingReceipt(String riderName, String pickupStop, String dropStop,
                              Double legDistanceKm, Double farePaid, Double soloCostSaved,
                              String couponUsed, Integer seatNumber, Boolean ecoBoostApplied) {
            this.receiptId = rideId + "-S" + seatNumber;
            this.riderName = riderName;
            this.pickupStop = pickupStop;
            this.dropStop = dropStop;
            this.legDistanceKm = legDistanceKm;
            this.farePaid = farePaid;
            this.soloCostSaved = soloCostSaved;
            this.couponUsed = couponUsed == null || couponUsed.isBlank() ? "NONE" : couponUsed.trim().toUpperCase();
            this.seatNumber = seatNumber;
            this.ecoBoostApplied = ecoBoostApplied;
            this.bookedAt = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        }

        public String getReceiptId() {
            return receiptId;
        }

        public String getRiderName() {
            return riderName;
        }

        public String getPickupStop() {
            return pickupStop;
        }

        public String getDropStop() {
            return dropStop;
        }

        public Double getLegDistanceKm() {
            return legDistanceKm;
        }

        public Double getFarePaid() {
            return farePaid;
        }

        public Double getSoloCostSaved() {
            return soloCostSaved;
        }

        public String getCouponUsed() {
            return couponUsed;
        }

        public Integer getSeatNumber() {
            return seatNumber;
        }

        public Boolean getEcoBoostApplied() {
            return ecoBoostApplied;
        }

        public String getBookedAt() {
            return bookedAt;
        }

        /**
         * Links back to enclosing RideOffer instance.
         */
        public String getParentRideSummary() {
            return String.format("%s (%s -> %s @ %s)", rideId, originStop, destinationStop, departureTime);
        }

        @Override
        public String toString() {
            return String.format("[%s] %s | %s -> %s (%.1f km) | Fare: Rs.%.2f (Saved Rs.%.2f) | Coupon: %s",
                    receiptId, riderName, pickupStop, dropStop, legDistanceKm, farePaid, soloCostSaved, couponUsed);
        }
    }

    /**
     * Parsed route input holder for strings like "UDUPI_BUS_STAND->COLLEGE@08:30".
     */
    public static final class ParsedRouteInput {
        public final String originStop;
        public final String destinationStop;
        public final String departureTime;

        public ParsedRouteInput(String originStop, String destinationStop, String departureTime) {
            this.originStop = originStop;
            this.destinationStop = destinationStop;
            this.departureTime = departureTime;
        }
    }

    /**
     * Parses formatted input such as "UDUPI_BUS_STAND->COLLEGE@08:30".
     */
    public static ParsedRouteInput parseRideInput(String rawInput) throws RouteMismatchException {
        if (rawInput == null || !rawInput.contains("->") || !rawInput.contains("@")) {
            throw new RouteMismatchException(
                    "Invalid format '" + rawInput + "'. Expected 'ORIGIN->DESTINATION@HH:MM' (e.g., UDUPI_BUS_STAND->COLLEGE@08:30).");
        }
        String cleaned = rawInput.trim().toUpperCase();
        int arrowIdx = cleaned.indexOf("->");
        int atIdx = cleaned.indexOf("@");
        if (arrowIdx <= 0 || atIdx <= arrowIdx + 2 || atIdx >= cleaned.length() - 1) {
            throw new RouteMismatchException("Malformed ride specification: " + rawInput);
        }
        String origin = cleaned.substring(0, arrowIdx).trim();
        String destination = cleaned.substring(arrowIdx + 2, atIdx).trim();
        String time = cleaned.substring(atIdx + 1).trim();

        // Validate stops exist in 2D RouteMatrix
        RouteMatrix.indexOfStop(origin);
        RouteMatrix.indexOfStop(destination);
        if (origin.equals(destination)) {
            throw new RouteMismatchException(origin + "->" + destination, "Origin and destination cannot be identical");
        }
        return new ParsedRouteInput(origin, destination, time);
    }

    /**
     * Primary constructor using formatted ride string.
     */
    public RideOffer(String formattedRouteInput, CampusVehicle vehicle) throws RouteMismatchException {
        ParsedRouteInput parsed = parseRideInput(formattedRouteInput);
        this.rideId = "RIDE-" + (nextRideNumber++);
        this.originStop = parsed.originStop;
        this.destinationStop = parsed.destinationStop;
        this.departureTime = parsed.departureTime;
        this.vehicle = vehicle;
        this.totalDistanceKm = Double.valueOf(RouteMatrix.getDistanceKm(originStop, destinationStop));
        this.status = vehicle.hasAvailableSeat() ? RideStatus.OPEN : RideStatus.FULL;
    }

    /**
     * Overloaded constructor taking explicit stop codes and time.
     */
    public RideOffer(String originStop, String destinationStop, String departureTime, CampusVehicle vehicle)
            throws RouteMismatchException {
        this(String.format("%s->%s@%s", originStop, destinationStop, departureTime), vehicle);
    }

    /**
     * Thread-safe seat booking using synchronized + wait()/notifyAll().
     * Waits briefly if the ride dispatch gate is temporarily paused by coordinator,
     * then checks route compatibility and pillion seat availability.
     */
    public synchronized BookingReceipt bookPillionSeat(String riderName, String pickupStop,
                                                      String dropStop, String couponCode)
            throws NoSeatsLeftException, RouteMismatchException {

        while (!dispatchGateOpen) {
            try {
                wait(1500);
                if (!dispatchGateOpen) {
                    break;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new NoSeatsLeftException("Booking interrupted while waiting for ride lock on " + rideId);
            }
        }

        if (status == RideStatus.ON_THE_WAY || status == RideStatus.COMPLETED) {
            throw new NoSeatsLeftException("Ride " + rideId + " is already " + status.name() + ".");
        }

        if (!RouteMatrix.isSegmentCompatible(originStop, destinationStop, pickupStop, dropStop)) {
            throw new RouteMismatchException(pickupStop + "->" + dropStop, originStop + "->" + destinationStop);
        }

        if (!vehicle.hasAvailableSeat()) {
            this.status = RideStatus.FULL;
            throw new NoSeatsLeftException(rideId, vehicle.getMaxPillionSeats());
        }

        vehicle.occupySeat();
        Integer seatNum = Integer.valueOf(vehicle.getOccupiedPillionSeats());
        Double legKm = Double.valueOf(RouteMatrix.getDistanceKm(pickupStop, dropStop));

        int totalPeopleOnVehicle = 1 + vehicle.getOccupiedPillionSeats();
        double splitFare = vehicle.calculateSplitShare(legKm, totalPeopleOnVehicle, couponCode);
        double soloCost = vehicle.calculateRideCost(legKm);
        double saved = Math.max(0.0, Math.round((soloCost - splitFare) * 100.0) / 100.0);
        Boolean ecoBoost = Boolean.valueOf(vehicle.getCo2GramsPerKm() == 0.0 || Shareable.isValidCoupon(couponCode));

        BookingReceipt receipt = new BookingReceipt(
                riderName,
                pickupStop.trim().toUpperCase(),
                dropStop.trim().toUpperCase(),
                legKm,
                Double.valueOf(splitFare),
                Double.valueOf(saved),
                couponCode,
                seatNum,
                ecoBoost
        );
        bookings.add(receipt);

        if (!vehicle.hasAvailableSeat()) {
            this.status = RideStatus.FULL;
        }
        notifyAll();
        return receipt;
    }

    /**
     * Temporarily holds dispatch gate to demonstrate wait()/notifyAll() thread coordination.
     */
    public synchronized void pauseDispatchGate() {
        this.dispatchGateOpen = false;
    }

    public synchronized void openDispatchGateAndNotify() {
        this.dispatchGateOpen = true;
        notifyAll();
    }

    /**
     * Releases a seat (cancellation) and wakes any waiting threads via notifyAll().
     */
    public synchronized boolean cancelLastSeat() {
        if (bookings.isEmpty()) {
            return false;
        }
        bookings.remove(bookings.size() - 1);
        vehicle.releaseSeat();
        if (status == RideStatus.FULL && vehicle.hasAvailableSeat()) {
            status = RideStatus.OPEN;
        }
        notifyAll();
        return true;
    }

    public synchronized void updateStatus(RideStatus newStatus) {
        this.status = newStatus;
        notifyAll();
    }

    public String getRideId() {
        return rideId;
    }

    public String getOriginStop() {
        return originStop;
    }

    public String getDestinationStop() {
        return destinationStop;
    }

    public String getDepartureTime() {
        return departureTime;
    }

    public CampusVehicle getVehicle() {
        return vehicle;
    }

    public Double getTotalDistanceKm() {
        return totalDistanceKm;
    }

    public synchronized RideStatus getStatus() {
        return status;
    }

    public synchronized List<BookingReceipt> getBookings() {
        return Collections.unmodifiableList(new ArrayList<>(bookings));
    }

    public String getFormattedRouteSpec() {
        return String.format("%s->%s@%s", originStop, destinationStop, departureTime);
    }
}
