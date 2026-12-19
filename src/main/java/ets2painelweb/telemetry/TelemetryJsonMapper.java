package ets2painelweb.telemetry;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class TelemetryJsonMapper {

    public static final int TRAILER_COUNT = 10;

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final LocalDateTime YEAR_ONE = LocalDateTime.of(1, 1, 1, 0, 0, 0);
    private static final float ADBLUE_AVERAGE_CONSUMPTION_REMOVED_IN_SDK_1_9 = 0.0f;
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss'Z'");

    public record GameProcessState(boolean running, String gameName) {}

    private TelemetryJsonMapper() {}

    public static String secondsSinceYearOneToIsoDate(long seconds) {
        if (seconds < 0) seconds = 0;
        return ISO.format(YEAR_ONE.plusSeconds(seconds));
    }

    public static String minutesSinceYearOneToIsoDate(long minutes) {
        return secondsSinceYearOneToIsoDate(minutes * 60L);
    }

    public static ObjectNode toJson(TelemetrySnapshot r, GameProcessState state) {
        ObjectNode root = JSON.createObjectNode();
        root.set("game", game(r, state));
        root.set("truck", truck(r));
        for (int i = 0; i < TRAILER_COUNT; i++) {
            root.set("trailer" + (i + 1), trailer(r, i));
        }
        root.set("job", job(r));
        root.set("cargo", cargo(r));
        root.set("navigation", navigation(r));
        root.set("finedEvent", finedEvent(r));
        root.set("jobEvent", jobEvent(r));
        root.set("tollgateEvent", tollgateEvent(r));
        root.set("ferryEvent", ferryEvent(r));
        root.set("trainEvent", trainEvent(r));
        return root;
    }

    static ObjectNode game(TelemetrySnapshot r, GameProcessState s) {
        ObjectNode n = JSON.createObjectNode();
        n.put("connected", r.i32("ets2_telemetry_plugin_revision") != 0 && s.running() && r.i32("timeAbsolute") != 0);
        if (s.gameName() == null) n.putNull("gameName"); else n.put("gameName", s.gameName());
        n.put("paused", r.bool("paused"));
        n.put("time", minutesSinceYearOneToIsoDate(r.i32("timeAbsolute")));
        n.put("timeScale", r.f32("localScale"));
        n.put("nextRestStopTime", minutesSinceYearOneToIsoDate(r.i32("nextRestStop")));
        n.put("version", r.i32("ets2_version_major") + "." + r.i32("ets2_version_minor"));
        n.put("telemetryPluginVersion", String.valueOf(r.i32("ets2_telemetry_plugin_revision")));
        n.put("maxTrailerCount", r.i32("maxTrailerCount"));
        return n;
    }

    static ObjectNode truck(TelemetrySnapshot r) {
        ObjectNode n = JSON.createObjectNode();
        n.put("id", r.utf8String("truckMakeId"));
        n.put("make", r.utf8String("truckMake"));
        n.put("model", r.utf8String("truckModel"));
        n.put("speed", r.f32("speed") * 3.6f);
        n.put("cruiseControlSpeed", r.f32("cruiseControlSpeed") * 3.6f);
        n.put("cruiseControlOn", r.bool("cruiseControl"));
        n.put("odometer", r.f32("truckOdometer"));
        n.put("gear", r.i32("gear"));
        n.put("displayedGear", r.i32("displayedGear"));
        n.put("forwardGears", r.i32("gearsForward"));
        n.put("reverseGears", r.i32("gearsReverse"));
        n.put("shifterType", r.utf8String("shifterType"));
        n.put("engineRpm", r.f32("engineRpm"));
        n.put("engineRpmMax", r.f32("engineRpmMax"));
        n.put("fuel", r.f32("fuel"));
        n.put("fuelCapacity", r.f32("fuelCapacity"));
        n.put("fuelAverageConsumption", r.f32("fuelAvgConsumption"));
        n.put("fuelWarningFactor", r.f32("fuelWarningFactor"));
        n.put("fuelWarningOn", r.bool("fuelWarning"));
        n.put("wearEngine", r.f32("wearEngine"));
        n.put("wearTransmission", r.f32("wearTransmission"));
        n.put("wearCabin", r.f32("wearCabin"));
        n.put("wearChassis", r.f32("wearChassis"));
        n.put("wearWheels", r.f32("wearWheels"));
        n.put("userSteer", r.f32("userSteer"));
        n.put("userThrottle", r.f32("userThrottle"));
        n.put("userBrake", r.f32("userBrake"));
        n.put("userClutch", r.f32("userClutch"));
        n.put("gameSteer", r.f32("gameSteer"));
        n.put("gameThrottle", r.f32("gameThrottle"));
        n.put("gameBrake", r.f32("gameBrake"));
        n.put("gameClutch", r.f32("gameClutch"));
        n.put("shifterSlot", r.i32("shifterSlot"));
        n.put("engineOn", r.bool("engineEnabled"));
        n.put("electricOn", r.bool("electricEnabled"));
        n.put("wipersOn", r.bool("wipers"));
        n.put("retarderBrake", r.i32("retarderBrake"));
        n.put("retarderStepCount", r.i32("retarderStepCount"));
        n.put("parkBrakeOn", r.bool("parkBrake"));
        n.put("motorBrakeOn", r.bool("motorBrake"));
        n.put("brakeTemperature", r.f32("brakeTemperature"));
        n.put("adblue", r.f32("adblue"));
        n.put("adblueCapacity", r.f32("adblueCapacity"));
        n.put("adblueAverageConsumption", ADBLUE_AVERAGE_CONSUMPTION_REMOVED_IN_SDK_1_9);
        n.put("adblueWarningOn", r.bool("adblueWarning"));
        n.put("airPressure", r.f32("airPressure"));
        n.put("airPressureWarningOn", r.bool("airPressureWarning"));
        n.put("airPressureWarningValue", r.f32("airPressureWarningValue"));
        n.put("airPressureEmergencyOn", r.bool("airPressureEmergency"));
        n.put("airPressureEmergencyValue", r.f32("airPressureEmergencyValue"));
        n.put("oilTemperature", r.f32("oilTemperature"));
        n.put("oilPressure", r.f32("oilPressure"));
        n.put("oilPressureWarningOn", r.bool("oilPressureWarning"));
        n.put("oilPressureWarningValue", r.f32("oilPressureWarningValue"));
        n.put("waterTemperature", r.f32("waterTemperature"));
        n.put("waterTemperatureWarningOn", r.bool("waterTemperatureWarning"));
        n.put("waterTemperatureWarningValue", r.f32("waterTemperatureWarningValue"));
        n.put("batteryVoltage", r.f32("batteryVoltage"));
        n.put("batteryVoltageWarningOn", r.bool("batteryVoltageWarning"));
        n.put("batteryVoltageWarningValue", r.f32("batteryVoltageWarningValue"));
        float dash = r.f32("lightsDashboard");
        n.put("lightsDashboardValue", dash);
        n.put("lightsDashboardOn", dash > 0);
        n.put("blinkerLeftActive", r.bool("blinkerLeftActive"));
        n.put("blinkerRightActive", r.bool("blinkerRightActive"));
        n.put("blinkerLeftOn", r.bool("blinkerLeftOn"));
        n.put("blinkerRightOn", r.bool("blinkerRightOn"));
        n.put("lightsParkingOn", r.bool("lightsParking"));
        n.put("lightsBeamLowOn", r.bool("lightsBeamLow"));
        n.put("lightsBeamHighOn", r.bool("lightsBeamHigh"));
        n.put("lightsAuxFrontOn", r.i32("lightsAuxFront") != 0);
        n.put("lightsAuxRoofOn", r.i32("lightsAuxRoof") != 0);
        n.put("lightsBeaconOn", r.bool("lightsBeacon"));
        n.put("lightsBrakeOn", r.bool("lightsBrake"));
        n.put("lightsReverseOn", r.bool("lightsReverse"));
        n.set("placement", placement(r.f64("coordinateX"), r.f64("coordinateY"), r.f64("coordinateZ"),
                r.f64("rotationX"), r.f64("rotationY"), r.f64("rotationZ")));
        n.set("acceleration", vector(r.f32("accelerationX"), r.f32("accelerationY"), r.f32("accelerationZ")));
        n.set("head", vector(r.f32("headPositionX"), r.f32("headPositionY"), r.f32("headPositionZ")));
        n.set("cabin", vector(r.f32("cabinPositionX"), r.f32("cabinPositionY"), r.f32("cabinPositionZ")));
        n.set("hook", vector(r.f32("hookPositionX"), r.f32("hookPositionY"), r.f32("hookPositionZ")));
        n.put("licensePlate", r.utf8String("truckLicensePlate"));
        n.put("licensePlateCountryId", r.utf8String("truckLicensePlateCountryId"));
        n.put("licensePlateCountry", r.utf8String("truckLicensePlateCountry"));
        return n;
    }

    static ObjectNode trailer(TelemetrySnapshot r, int i) {
        String p = "trailer" + i;
        ObjectNode n = JSON.createObjectNode();
        String id = r.utf8String(p + "id");
        n.put("trailerNumber", i + 1);
        n.put("attached", isAttachedCountingOnlyWhenFirstTrailerIsAttached(r, p));
        n.put("present", !id.isEmpty());
        n.put("id", id);
        n.put("name", r.utf8String(p + "name"));
        n.put("wearWheels", r.f32(p + "wearWheels"));
        n.put("wearChassis", r.f32(p + "wearChassis"));
        n.put("cargoDamage", r.f32(p + "cargoDamage"));
        n.put("cargoAccessoryId", r.utf8String(p + "CargoAccessoryId"));
        n.put("brandId", r.utf8String(p + "brandId"));
        n.put("brand", r.utf8String(p + "brand"));
        n.put("bodyType", r.utf8String(p + "bodyType"));
        n.put("cargo", perTrailerCargoNameFallingBackToBodyType(r, p));
        n.put("licensePlate", r.utf8String(p + "licensePlate"));
        n.put("licensePlateCountry", r.utf8String(p + "licensePlateCountry"));
        n.put("licensePlateCountryId", r.utf8String(p + "licensePlateCountryId"));
        n.put("chainType", r.utf8String(p + "chainType"));
        n.set("placement", placement(r.f64(p + "worldX"), r.f64(p + "worldY"), r.f64(p + "worldZ"),
                r.f64(p + "rotationX"), r.f64(p + "rotationY"), r.f64(p + "rotationZ")));
        return n;
    }

    static ObjectNode navigation(TelemetrySnapshot r) {
        ObjectNode n = JSON.createObjectNode();
        n.put("estimatedTime", secondsSinceYearOneToIsoDate((int) r.f32("navigationTime")));
        n.put("estimatedDistance", (int) r.f32("navigationDistance"));
        float limit = r.f32("navigationSpeedLimit");
        n.put("speedLimit", limit > 0 ? (int) Math.rint(limit * 3.6f) : 0);
        return n;
    }

    static ObjectNode job(TelemetrySnapshot r) {
        ObjectNode n = JSON.createObjectNode();
        int deadline = r.i32("jobDeadline");
        n.put("income", (int) r.u64("jobIncome"));
        n.put("deadlineTime", minutesSinceYearOneToIsoDate(deadline));
        n.put("remainingTime", deadline > 0 ? minutesSinceYearOneToIsoDate(deadline - r.i32("timeAbsolute")) : minutesSinceYearOneToIsoDate(0));
        n.put("sourceCity", r.utf8String("jobCitySource"));
        n.put("sourceCompany", r.utf8String("jobCompanySource"));
        n.put("destinationCityId", r.utf8String("jobCityDestinationId"));
        n.put("destinationCompanyId", r.utf8String("jobCompanyDestinationId"));
        n.put("destinationCity", r.utf8String("jobCityDestination"));
        n.put("destinationCompany", r.utf8String("jobCompanyDestination"));
        n.put("specialTransport", r.bool("specialJob"));
        n.put("jobMarket", r.utf8String("jobMarket"));
        return n;
    }

    static ObjectNode cargo(TelemetrySnapshot r) {
        ObjectNode n = JSON.createObjectNode();
        n.put("cargoLoaded", r.bool("isCargoLoaded"));
        n.put("cargoId", r.utf8String("cargoId"));
        n.put("cargo", r.utf8String("cargo"));
        n.put("mass", r.f32("cargoMass"));
        n.put("unitMass", r.f32("unitMass"));
        n.put("unitCount", r.i32("unitCount"));
        n.put("damage", r.f32("cargoDamage"));
        return n;
    }

    static ObjectNode finedEvent(TelemetrySnapshot r) {
        ObjectNode n = JSON.createObjectNode();
        n.put("fineOffense", r.utf8String("fineOffence"));
        n.put("fineAmount", (int) r.i64("fineAmount"));
        n.put("fined", r.bool("fined"));
        return n;
    }

    static ObjectNode jobEvent(TelemetrySnapshot r) {
        ObjectNode n = JSON.createObjectNode();
        n.put("jobFinished", r.bool("jobFinished"));
        n.put("jobCancelled", r.bool("jobCancelled"));
        n.put("jobDelivered", r.bool("jobDelivered"));
        n.put("cancelPenalty", (int) r.i64("jobCancelledPenalty"));
        n.put("revenue", (int) r.i64("jobDeliveredRevenue"));
        n.put("earnedXp", r.i32("jobDeliveredEarnedXp"));
        n.put("cargoDamage", r.f32("cargoDamage"));
        n.put("distance", (int) r.f32("navigationDistance"));
        n.put("deliveryTime", minutesSinceYearOneToIsoDate((int) r.u32("jobDeliveredDeliveryTime")));
        n.put("autoparkUsed", r.bool("jobDelieveredAutoparkUsed"));
        n.put("autoloadUsed", r.bool("jobDeliveredAutoloadUsed"));
        return n;
    }

    static ObjectNode tollgateEvent(TelemetrySnapshot r) {
        ObjectNode n = JSON.createObjectNode();
        n.put("tollgateUsed", r.bool("tollgate"));
        n.put("payAmount", (int) r.i64("tollgatePayAmount"));
        return n;
    }

    static ObjectNode ferryEvent(TelemetrySnapshot r) {
        ObjectNode n = JSON.createObjectNode();
        n.put("ferryUsed", r.bool("ferry"));
        n.put("sourceName", r.utf8String("ferrySourceName"));
        n.put("targetName", r.utf8String("ferryTargetName"));
        n.put("sourceId", r.utf8String("ferrySourceId"));
        n.put("targetId", r.utf8String("ferryTargetId"));
        n.put("payAmount", (int) r.i64("ferryPayAmount"));
        return n;
    }

    static ObjectNode trainEvent(TelemetrySnapshot r) {
        ObjectNode n = JSON.createObjectNode();
        n.put("trainUsed", r.bool("train"));
        n.put("sourceName", r.utf8String("trainSourceName"));
        n.put("targetName", r.utf8String("trainTargetName"));
        n.put("sourceId", r.utf8String("trainSourceId"));
        n.put("targetId", r.utf8String("trainTargetId"));
        n.put("payAmount", (int) r.i64("trainPayAmount"));
        return n;
    }

    private static boolean isAttachedCountingOnlyWhenFirstTrailerIsAttached(TelemetrySnapshot r, String trailerPrefix) {
        return r.bool("trailer0attached") && r.bool(trailerPrefix + "attached");
    }

    private static String perTrailerCargoNameFallingBackToBodyType(TelemetrySnapshot r, String trailerPrefix) {
        return r.utf8String(trailerPrefix + "bodyType");
    }

    private static ObjectNode vector(float x, float y, float z) {
        ObjectNode n = JSON.createObjectNode();
        n.put("x", x);
        n.put("y", y);
        n.put("z", z);
        return n;
    }

    private static ObjectNode placement(double x, double y, double z, double heading, double pitch, double roll) {
        ObjectNode n = JSON.createObjectNode();
        n.put("x", x);
        n.put("y", y);
        n.put("z", z);
        n.put("heading", heading);
        n.put("pitch", pitch);
        n.put("roll", roll);
        return n;
    }
}
