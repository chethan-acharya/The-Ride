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
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Lightweight zero-dependency Java HTTP server powering The Ride website
 * and connecting UI actions directly to the live Java OOP backend.
 */
public class CampusRideWebServer {

    private static final int DEFAULT_PORT = 8080;
    private final RideMatcher matcher = new RideMatcher();
    private final Path webRoot;

    public CampusRideWebServer(Path webRoot) {
        this.webRoot = webRoot;
    }

    public static void main(String[] args) throws IOException {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }
        Path webRoot = resolveWebRoot();
        CampusRideWebServer serverApp = new CampusRideWebServer(webRoot);
        serverApp.start(port);
    }

    private static Path resolveWebRoot() {
        Path p1 = Paths.get("src", "main", "resources", "web").toAbsolutePath();
        if (Files.isDirectory(p1)) {
            return p1;
        }
        return Paths.get("web").toAbsolutePath();
    }

    public void start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newFixedThreadPool(8));

        server.createContext("/api/state", this::handleGetState);
        server.createContext("/api/rides", this::handleRides);
        server.createContext("/api/book", this::handleBook);
        server.createContext("/api/status", this::handleStatusUpdate);
        server.createContext("/api/fare-split", this::handleFareSplit);
        server.createContext("/api/race", this::handleRace);
        server.createContext("/api/coupon", this::handleCouponCheck);
        server.createContext("/", this::handleStatic);

        server.start();
        System.out.println("The Ride Java Server running at http://localhost:" + port);
        System.out.println("Serving static UI from: " + webRoot);
    }

    private void handleGetState(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        sendJson(exchange, 200, buildStateJson());
    }

    private void handleRides(HttpExchange exchange) throws IOException {
        if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 200, buildStateJson());
            return;
        }
        if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            Map<String, String> body = parseFlatJson(readBody(exchange));
            try {
                String route = body.getOrDefault("route", "UDUPI_BUS_STAND->COLLEGE@08:30");
                String vehicleType = body.getOrDefault("vehicleType", "Scooter");
                String modelName = body.getOrDefault("modelName",
                        "ElectricScooter".equalsIgnoreCase(vehicleType) ? "Ather 450X" : "Honda Activa 6G");
                String ownerName = body.getOrDefault("ownerName", "SMVITM Rider");
                int seats = Integer.parseInt(body.getOrDefault("seats", "1"));
                int battery = Integer.parseInt(body.getOrDefault("battery", "90"));

                RideOffer created = matcher.createRide(route, vehicleType, modelName, ownerName, seats, battery);
                sendJson(exchange, 201, "{\"ok\":true,\"createdRide\":" + rideToJson(created)
                        + ",\"state\":" + buildStateJson() + "}");
            } catch (RouteMismatchException | IllegalArgumentException e) {
                sendJson(exchange, 400, "{\"ok\":false,\"exception\":\"" + esc(e.getClass().getSimpleName())
                        + "\",\"error\":\"" + esc(e.getMessage()) + "\"}");
            }
            return;
        }
        sendJson(exchange, 405, "{\"error\":\"Method not allowed\"}");
    }

    private void handleBook(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        Map<String, String> body = parseFlatJson(readBody(exchange));
        try {
            String rideId = body.getOrDefault("rideId", "");
            String riderName = body.getOrDefault("riderName", "Guest Student");
            String pickupStop = body.getOrDefault("pickupStop", "UDUPI_BUS_STAND");
            String dropStop = body.getOrDefault("dropStop", "COLLEGE");
            String couponCode = body.getOrDefault("couponCode", "");

            RideOffer.BookingReceipt receipt = matcher.bookSeat(rideId, riderName, pickupStop, dropStop, couponCode);
            sendJson(exchange, 200, "{\"ok\":true,\"receipt\":" + receiptToJson(receipt)
                    + ",\"couponNote\":\"" + esc(Shareable.describeCoupon(couponCode)) + "\""
                    + ",\"state\":" + buildStateJson() + "}");
        } catch (NoSeatsLeftException | RouteMismatchException e) {
            sendJson(exchange, 409, "{\"ok\":false,\"exception\":\"" + esc(e.getClass().getSimpleName())
                    + "\",\"error\":\"" + esc(e.getMessage()) + "\"}");
        }
    }

    private void handleStatusUpdate(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        Map<String, String> body = parseFlatJson(readBody(exchange));
        try {
            String rideId = body.getOrDefault("rideId", "");
            String status = body.getOrDefault("status", "OPEN");
            RideOffer updated = matcher.advanceRideStatus(rideId, status);
            sendJson(exchange, 200, "{\"ok\":true,\"ride\":" + rideToJson(updated)
                    + ",\"state\":" + buildStateJson() + "}");
        } catch (IllegalArgumentException e) {
            sendJson(exchange, 400, "{\"ok\":false,\"error\":\"" + esc(e.getMessage()) + "\"}");
        }
    }

    private void handleFareSplit(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        Map<String, String> body = parseFlatJson(readBody(exchange));
        try {
            String stopsCsv = body.getOrDefault("stops", "0,2,4,5");
            String ridersCsv = body.getOrDefault("riders", "2,3,3");
            String vehicleType = body.getOrDefault("vehicleType", "Scooter");
            String couponCode = body.getOrDefault("couponCode", "");

            String[] stopTokens = stopsCsv.split(",");
            int[] stopIndices = new int[stopTokens.length];
            for (int i = 0; i < stopTokens.length; i++) {
                stopIndices[i] = Integer.parseInt(stopTokens[i].trim());
            }
            String[] riderTokens = ridersCsv.split(",");
            int[] ridersPerLeg = new int[riderTokens.length];
            for (int i = 0; i < riderTokens.length; i++) {
                ridersPerLeg[i] = Integer.parseInt(riderTokens[i].trim());
            }

            CampusVehicle vehicle = "ElectricScooter".equalsIgnoreCase(vehicleType)
                    ? new ElectricScooter("SIM-EV", "Ather 450X", "SimHost", 2, 95)
                    : new Scooter("SIM-SC", "Honda Activa 6G", "SimHost", 2);

            List<RouteMatrix.RecursiveLegBreakdown> frames =
                    RouteMatrix.traceMultiStopFareSplit(stopIndices, ridersPerLeg, vehicle);
            double recursiveTotal = RouteMatrix.multiStopFareSplit(stopIndices, ridersPerLeg, vehicle, 0);

            double totalKm = 0.0;
            for (RouteMatrix.RecursiveLegBreakdown f : frames) {
                totalKm += f.segmentKm;
            }
            double soloTotal = vehicle.calculateRideCost(totalKm);
            double discountedPerRider = Shareable.isValidCoupon(couponCode)
                    ? Math.round(recursiveTotal * (1.0 - getCouponDiscountFraction(couponCode)) * 100.0) / 100.0
                    : recursiveTotal;

            StringBuilder json = new StringBuilder();
            json.append("{\"ok\":true");
            json.append(",\"vehicleCategory\":\"").append(esc(vehicle.getVehicleCategory())).append("\"");
            json.append(",\"costPerKm\":").append(vehicle.calculateCostPerKm());
            json.append(",\"totalKm\":").append(Math.round(totalKm * 10.0) / 10.0);
            json.append(",\"soloTotal\":").append(soloTotal);
            json.append(",\"recursivePerRider\":").append(recursiveTotal);
            json.append(",\"afterCouponPerRider\":").append(discountedPerRider);
            json.append(",\"couponNote\":\"").append(esc(Shareable.describeCoupon(couponCode))).append("\"");
            json.append(",\"frames\":[");
            for (int i = 0; i < frames.size(); i++) {
                RouteMatrix.RecursiveLegBreakdown f = frames.get(i);
                if (i > 0) json.append(",");
                json.append("{")
                        .append("\"depth\":").append(f.depth)
                        .append(",\"fromStop\":\"").append(esc(f.fromStop)).append("\"")
                        .append(",\"toStop\":\"").append(esc(f.toStop)).append("\"")
                        .append(",\"segmentKm\":").append(f.segmentKm)
                        .append(",\"riders\":").append(f.ridersSharingSegment)
                        .append(",\"segmentCost\":").append(f.segmentCost)
                        .append(",\"perRiderShare\":").append(f.perRiderShare)
                        .append(",\"cumulative\":").append(f.cumulativePerRiderCost)
                        .append("}");
            }
            json.append("]}");
            sendJson(exchange, 200, json.toString());
        } catch (Exception e) {
            sendJson(exchange, 400, "{\"ok\":false,\"error\":\"" + esc(e.getMessage()) + "\"}");
        }
    }

    private double getCouponDiscountFraction(String coupon) {
        if (!Shareable.isValidCoupon(coupon)) return 0.0;
        return switch (coupon.trim().toUpperCase()) {
            case "SMVITM20" -> 0.20;
            case "ECORIDE" -> 0.25;
            case "FIRSTPILLION" -> 0.15;
            default -> 0.0;
        };
    }

    private void handleRace(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        Map<String, String> body = parseFlatJson(readBody(exchange));
        try {
            int seats = Integer.parseInt(body.getOrDefault("seats", "2"));
            boolean useElectric = Boolean.parseBoolean(body.getOrDefault("electric", "true"));
            String ridersCsv = body.getOrDefault("riders", "Ananya,Rohan,Kiran,Diya,Vikram");
            List<String> riderNames = new ArrayList<>();
            for (String s : ridersCsv.split(",")) {
                if (!s.isBlank()) {
                    riderNames.add(s.trim());
                }
            }
            if (riderNames.size() < 2) {
                riderNames = Arrays.asList("Ananya", "Rohan", "Kiran", "Diya");
            }

            List<RiderRequestThread.RaceEvent> events = matcher.runConcurrencyRace(seats, useElectric, riderNames);
            StringBuilder json = new StringBuilder();
            json.append("{\"ok\":true,\"seatsAvailable\":").append(seats)
                    .append(",\"totalThreads\":").append(riderNames.size())
                    .append(",\"events\":[");
            for (int i = 0; i < events.size(); i++) {
                RiderRequestThread.RaceEvent ev = events.get(i);
                if (i > 0) json.append(",");
                json.append("{")
                        .append("\"elapsedMs\":").append(ev.elapsedMs)
                        .append(",\"threadName\":\"").append(esc(ev.threadName)).append("\"")
                        .append(",\"riderName\":\"").append(esc(ev.riderName)).append("\"")
                        .append(",\"status\":\"").append(esc(ev.status)).append("\"")
                        .append(",\"message\":\"").append(esc(ev.message)).append("\"")
                        .append(",\"farePaid\":").append(ev.farePaid)
                        .append("}");
            }
            json.append("],\"state\":").append(buildStateJson()).append("}");
            sendJson(exchange, 200, json.toString());
        } catch (Exception e) {
            sendJson(exchange, 500, "{\"ok\":false,\"error\":\"" + esc(e.getMessage()) + "\"}");
        }
    }

    private void handleCouponCheck(HttpExchange exchange) throws IOException {
        String query = exchange.getRequestURI().getQuery();
        String code = "";
        if (query != null && query.startsWith("code=")) {
            code = query.substring(5);
        }
        boolean valid = Shareable.isValidCoupon(code);
        String desc = Shareable.describeCoupon(code);
        sendJson(exchange, 200, "{\"valid\":" + valid + ",\"description\":\"" + esc(desc) + "\"}");
    }

    private void handleStatic(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if ("/".equals(path) || path.isEmpty()) {
            path = "/index.html";
        }
        Path target = webRoot.resolve(path.substring(1)).normalize();
        if (!target.startsWith(webRoot) || !Files.exists(target) || Files.isDirectory(target)) {
            byte[] notFound = "404 Not Found".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(404, notFound.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(notFound);
            }
            return;
        }
        String contentType = detectContentType(target.toString());
        byte[] bytes = Files.readAllBytes(target);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", contentType);
        headers.set("Cache-Control", "no-cache");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String detectContentType(String filename) {
        if (filename.endsWith(".html")) return "text/html; charset=utf-8";
        if (filename.endsWith(".css")) return "text/css; charset=utf-8";
        if (filename.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (filename.endsWith(".svg")) return "image/svg+xml";
        if (filename.endsWith(".jpg") || filename.endsWith(".jpeg")) return "image/jpeg";
        if (filename.endsWith(".png")) return "image/png";
        if (filename.endsWith(".webp")) return "image/webp";
        if (filename.endsWith(".json")) return "application/json; charset=utf-8";
        return "application/octet-stream";
    }

    private String buildStateJson() {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"totalVehiclesCreated\":").append(CampusVehicle.getTotalVehiclesCreated()).append(",");

        // Stops
        sb.append("\"stops\":[");
        for (int i = 0; i < RouteMatrix.STOPS.length; i++) {
            if (i > 0) sb.append(",");
            sb.append("{\"index\":").append(i)
                    .append(",\"code\":\"").append(esc(RouteMatrix.STOPS[i])).append("\"")
                    .append(",\"label\":\"").append(esc(RouteMatrix.STOP_LABELS[i])).append("\"}");
        }
        sb.append("],");

        // 2D Distance Matrix
        double[][] matrix = matcher.getDistanceMatrixSnapshot();
        sb.append("\"distances\":[");
        for (int i = 0; i < matrix.length; i++) {
            if (i > 0) sb.append(",");
            sb.append("[");
            for (int j = 0; j < matrix[i].length; j++) {
                if (j > 0) sb.append(",");
                sb.append(matrix[i][j]);
            }
            sb.append("]");
        }
        sb.append("],");

        // RideStatus Enum values()
        sb.append("\"statuses\":[");
        RideStatus[] statuses = RideStatus.values();
        for (int i = 0; i < statuses.length; i++) {
            if (i > 0) sb.append(",");
            sb.append("{\"name\":\"").append(statuses[i].name()).append("\"")
                    .append(",\"label\":\"").append(esc(statuses[i].getLabel())).append("\"")
                    .append(",\"color\":\"").append(statuses[i].getBadgeColorHex()).append("\"}");
        }
        sb.append("],");

        // Rides
        List<RideOffer> allRides = matcher.getAllRides();
        sb.append("\"rides\":[");
        for (int i = 0; i < allRides.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(rideToJson(allRides.get(i)));
        }
        sb.append("],");

        // Leaderboard
        List<RideMatcher.LeaderboardEntry> lb = matcher.getLeaderboardRanked();
        sb.append("\"leaderboard\":[");
        for (int i = 0; i < lb.size(); i++) {
            RideMatcher.LeaderboardEntry e = lb.get(i);
            if (i > 0) sb.append(",");
            sb.append("{")
                    .append("\"name\":\"").append(esc(e.studentName)).append("\"")
                    .append(",\"ridesShared\":").append(e.ridesShared)
                    .append(",\"rupeesSaved\":").append(e.rupeesSaved)
                    .append(",\"co2SavedGrams\":").append(e.co2SavedGrams)
                    .append(",\"ecoPoints\":").append(e.ecoPoints)
                    .append("}");
        }
        sb.append("]}");
        return sb.toString();
    }

    private String rideToJson(RideOffer r) {
        CampusVehicle v = r.getVehicle();
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"rideId\":\"").append(esc(r.getRideId())).append("\",");
        sb.append("\"originStop\":\"").append(esc(r.getOriginStop())).append("\",");
        sb.append("\"destinationStop\":\"").append(esc(r.getDestinationStop())).append("\",");
        sb.append("\"departureTime\":\"").append(esc(r.getDepartureTime())).append("\",");
        sb.append("\"routeSpec\":\"").append(esc(r.getFormattedRouteSpec())).append("\",");
        sb.append("\"totalDistanceKm\":").append(r.getTotalDistanceKm()).append(",");
        sb.append("\"status\":\"").append(r.getStatus().name()).append("\",");
        sb.append("\"statusLabel\":\"").append(esc(r.getStatus().getLabel())).append("\",");
        sb.append("\"vehicle\":{");
        sb.append("\"vehicleId\":\"").append(esc(v.getVehicleId())).append("\",");
        sb.append("\"category\":\"").append(esc(v.getVehicleCategory())).append("\",");
        sb.append("\"modelName\":\"").append(esc(v.getModelName())).append("\",");
        sb.append("\"ownerName\":\"").append(esc(v.getOwnerName())).append("\",");
        sb.append("\"costPerKm\":").append(v.calculateCostPerKm()).append(",");
        sb.append("\"co2GramsPerKm\":").append(v.getCo2GramsPerKm()).append(",");
        sb.append("\"maxSeats\":").append(v.getMaxPillionSeats()).append(",");
        sb.append("\"occupiedSeats\":").append(v.getOccupiedPillionSeats()).append(",");
        sb.append("\"remainingSeats\":").append(v.getRemainingSeats());
        if (v instanceof ElectricScooter ev) {
            sb.append(",\"batteryPercent\":").append(ev.getBatteryPercent());
        }
        sb.append("},");
        sb.append("\"bookings\":[");
        List<RideOffer.BookingReceipt> bookings = r.getBookings();
        for (int i = 0; i < bookings.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(receiptToJson(bookings.get(i)));
        }
        sb.append("]}");
        return sb.toString();
    }

    private String receiptToJson(RideOffer.BookingReceipt b) {
        return "{"
                + "\"receiptId\":\"" + esc(b.getReceiptId()) + "\","
                + "\"riderName\":\"" + esc(b.getRiderName()) + "\","
                + "\"pickupStop\":\"" + esc(b.getPickupStop()) + "\","
                + "\"dropStop\":\"" + esc(b.getDropStop()) + "\","
                + "\"legDistanceKm\":" + b.getLegDistanceKm() + ","
                + "\"farePaid\":" + b.getFarePaid() + ","
                + "\"soloCostSaved\":" + b.getSoloCostSaved() + ","
                + "\"couponUsed\":\"" + esc(b.getCouponUsed()) + "\","
                + "\"seatNumber\":" + b.getSeatNumber() + ","
                + "\"ecoBoostApplied\":" + b.getEcoBoostApplied() + ","
                + "\"bookedAt\":\"" + esc(b.getBookedAt()) + "\""
                + "}";
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /**
     * Parses flat JSON key-value payloads sent from our frontend.
     */
    private static Map<String, String> parseFlatJson(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null) return map;
        String trimmed = raw.trim();
        if (trimmed.startsWith("{")) trimmed = trimmed.substring(1);
        if (trimmed.endsWith("}")) trimmed = trimmed.substring(0, trimmed.length() - 1);

        List<String> pairs = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c == '"' && (i == 0 || trimmed.charAt(i - 1) != '\\')) {
                inQuotes = !inQuotes;
            }
            if (c == ',' && !inQuotes) {
                pairs.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        if (cur.length() > 0) pairs.add(cur.toString());

        for (String pair : pairs) {
            int colon = pair.indexOf(':');
            if (colon <= 0) continue;
            String k = unquote(pair.substring(0, colon).trim());
            String v = unquote(pair.substring(colon + 1).trim());
            map.put(k, v);
        }
        return map;
    }

    private static String unquote(String s) {
        if (s.startsWith("\"") && s.endsWith("\"") && s.length() >= 2) {
            s = s.substring(1, s.length() - 1);
        }
        return s.replace("\\\"", "\"").replace("\\\\", "\\");
    }

    private static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "application/json; charset=utf-8");
        headers.set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}
