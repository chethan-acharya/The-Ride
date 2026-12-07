# The Ride — Team 05 | Campus Ride-Share
**SMVITM, Bantakal — Department of AI & DS | 25CSIP320 (Object Oriented Programming with Java)**

> *Share empty pillion seats and split petrol & EV costs between campus riders.*

## Architecture & Rubric Mapping
- **Packages (`com.ride.*`)**: `com.ride.exception`, `com.ride.vehicle`, `com.ride.trip`, `com.ride.matching`, `com.ride.app`
- **M1 & M2**:
  - 2D Matrix `RouteMatrix.DISTANCES[stop][stop]` covering Udupi Bus Stand, Manipal Tiger Circle, Katapady Jn, Shirva Cross, Bantakal Gate, and SMVITM College
  - Recursive method `RouteMatrix.multiStopFareSplit(...)`
  - Overloaded constructors across `CampusVehicle`, `Scooter`, `ElectricScooter`, and `RideOffer`
  - Static counter `CampusVehicle.totalVehiclesCreated` & final constants
  - Inner class `RideOffer.BookingReceipt`
  - `switch`-driven console menu in `CampusRideConsoleApp`
- **M3**:
  - 3-level hierarchy: `CampusVehicle` (abstract) → `Scooter` → `ElectricScooter` overriding `calculateCostPerKm()` (dynamic method dispatch)
  - `Shareable` interface with `default`, `static`, and `private` methods (JDK 9+)
- **M4**:
  - Custom exceptions `NoSeatsLeftException` and `RouteMismatchException` with `try-catch-finally` & `throws`
  - `RiderRequestThread` concurrency using `synchronized`, `wait()`/`notifyAll()`, and `join()`
- **M5 & Testing**:
  - `RideStatus` enum (`OPEN`, `FULL`, `ON_THE_WAY`, `COMPLETED`) with `values()` and `valueOf()`
  - Wrapper classes (`Integer`, `Double`, `Boolean`), String parsing (`"UDUPI_BUS_STAND->COLLEGE@08:30"`)
  - 6 JUnit 5 unit tests in `src/test/java/com/ride/CampusRideTest.java`
- **Bonus Features**:
  - Live interactive **Web Dashboard** served via JDK `HttpServer` (`http://localhost:8080`)
  - **SMVITM Eco-Rider Leaderboard** & **Campus Coupon Codes** (`SMVITM20`, `ECORIDE`, `FIRSTPILLION`)
  - Colorful ANSI console UI in `CampusRideConsoleApp`

## Quick Start
- **Web App**: Run `run-web.bat` and open `http://localhost:8080`
- **Console App**: Run `run-console.bat`
- **JUnit Tests**: Run `run-tests.bat` (or `mvn test`)
