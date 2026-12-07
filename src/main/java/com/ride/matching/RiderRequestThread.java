package com.ride.matching;

import com.ride.exception.NoSeatsLeftException;
import com.ride.exception.RouteMismatchException;
import com.ride.trip.RideOffer;

import java.util.List;

/**
 * Worker thread representing a campus student concurrently requesting a pillion seat
 * on a shared RideOffer. Uses synchronized booking, wait()/notifyAll() coordination,
 * and try-catch-finally handling for custom exceptions.
 */
public class RiderRequestThread extends Thread {

    public static final class RaceEvent {
        public final long elapsedMs;
        public final String threadName;
        public final String riderName;
        public final String status; // WAITING, BOOKED, NO_SEATS, ROUTE_MISMATCH, FINISHED
        public final String message;
        public final double farePaid;

        public RaceEvent(long elapsedMs, String threadName, String riderName,
                         String status, String message, double farePaid) {
            this.elapsedMs = elapsedMs;
            this.threadName = threadName;
            this.riderName = riderName;
            this.status = status;
            this.message = message;
            this.farePaid = farePaid;
        }
    }

    private final RideOffer targetRide;
    private final String riderName;
    private final String pickupStop;
    private final String dropStop;
    private final String couponCode;
    private final long startEpochMs;
    private final List<RaceEvent> sharedEventLog;

    private boolean bookedSuccessfully = false;
    private RideOffer.BookingReceipt receipt;
    private String outcomeMessage;

    public RiderRequestThread(RideOffer targetRide, String riderName, String pickupStop,
                              String dropStop, String couponCode, long startEpochMs,
                              List<RaceEvent> sharedEventLog) {
        super("RiderThread-" + riderName);
        this.targetRide = targetRide;
        this.riderName = riderName;
        this.pickupStop = pickupStop;
        this.dropStop = dropStop;
        this.couponCode = couponCode;
        this.startEpochMs = startEpochMs;
        this.sharedEventLog = sharedEventLog;
    }

    @Override
    public void run() {
        recordEvent("WAITING", "Entered monitor queue for " + targetRide.getRideId()
                + " (" + pickupStop + " -> " + dropStop + ")", 0.0);
        try {
            // Attempt synchronized seat acquisition (may wait() if dispatch gate is held)
            RideOffer.BookingReceipt booked = targetRide.bookPillionSeat(
                    riderName, pickupStop, dropStop, couponCode);
            this.receipt = booked;
            this.bookedSuccessfully = true;
            this.outcomeMessage = "Confirmed Seat #" + booked.getSeatNumber()
                    + " | Fare Rs." + String.format("%.2f", booked.getFarePaid());
            recordEvent("BOOKED", outcomeMessage, booked.getFarePaid());
        } catch (NoSeatsLeftException e) {
            this.outcomeMessage = e.getMessage();
            recordEvent("NO_SEATS", e.getMessage(), 0.0);
        } catch (RouteMismatchException e) {
            this.outcomeMessage = e.getMessage();
            recordEvent("ROUTE_MISMATCH", e.getMessage(), 0.0);
        } finally {
            recordEvent("FINISHED", "Thread released monitor and completed execution.",
                    receipt != null ? receipt.getFarePaid() : 0.0);
        }
    }

    private void recordEvent(String status, String message, double fare) {
        if (sharedEventLog == null) {
            return;
        }
        synchronized (sharedEventLog) {
            long elapsed = Math.max(0L, System.currentTimeMillis() - startEpochMs);
            sharedEventLog.add(new RaceEvent(elapsed, getName(), riderName, status, message, fare));
        }
    }

    public boolean isBookedSuccessfully() {
        return bookedSuccessfully;
    }

    public RideOffer.BookingReceipt getReceipt() {
        return receipt;
    }

    public String getRiderName() {
        return riderName;
    }

    public String getOutcomeMessage() {
        return outcomeMessage;
    }
}
