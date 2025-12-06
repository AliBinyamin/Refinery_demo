public class RefineryEsdDemo {

    // Simple container for ESD output commands
    public static class EsdResult {
        public final String esdStatus;
        public final String feedValveCommand;
        public final String pumpCommand;

        public EsdResult(String esdStatus, String feedValveCommand, String pumpCommand) {
            this.esdStatus = esdStatus;
            this.feedValveCommand = feedValveCommand;
            this.pumpCommand = pumpCommand;
        }

        @Override
        public String toString() {
            return "ESD_STATUS=" + esdStatus +
                    ", FEED_VALVE=" + feedValveCommand +
                    ", PUMP=" + pumpCommand;
        }
    }

    // Basic range check used for both pressure and gas sensors
    private static boolean validate(double value, double min, double max) {
        return !Double.isNaN(value) && value >= min && value <= max;
    }

    // 2-out-of-3 voting logic (SIL-style sensor redundancy)
    private static boolean vote2oo3(boolean a, boolean b, boolean c) {
        int count = 0;
        if (a)
            count++;
        if (b)
            count++;
        if (c)
            count++;
        return count >= 2;
    }

    // Main ESD decision logic
    public static EsdResult evaluateEsd(
            double[] pressureBars, // 3 pressure readings
            double[] h2sPpm, // 3 gas readings
            boolean flameDetected) {
        if (pressureBars.length != 3 || h2sPpm.length != 3) {
            throw new IllegalArgumentException("Need exactly 3 pressure and 3 gas readings.");
        }

        final double PRESSURE_MAX = 90.0; // bar
        final double H2S_MAX = 50.0; // ppm

        // Fail-safe: any invalid sensor reading forces an emergency trip
        for (int i = 0; i < 3; i++) {
            if (!validate(pressureBars[i], 0.0, 150.0) ||
                    !validate(h2sPpm[i], 0.0, 500.0)) {
                return new EsdResult("TRIP", "CLOSE", "TRIP");
            }
        }

        boolean highPressureA = pressureBars[0] > PRESSURE_MAX;
        boolean highPressureB = pressureBars[1] > PRESSURE_MAX;
        boolean highPressureC = pressureBars[2] > PRESSURE_MAX;

        boolean highGasA = h2sPpm[0] > H2S_MAX;
        boolean highGasB = h2sPpm[1] > H2S_MAX;
        boolean highGasC = h2sPpm[2] > H2S_MAX;

        boolean pressureTrip = vote2oo3(highPressureA, highPressureB, highPressureC);
        boolean gasTrip = vote2oo3(highGasA, highGasB, highGasC);

        boolean emergency = pressureTrip || gasTrip || flameDetected;

        String valveCmd = emergency ? "CLOSE" : "OPEN";
        String pumpCmd = emergency ? "TRIP" : "RUN";
        String esdStatus = emergency ? "TRIP" : "NORMAL";

        return new EsdResult(esdStatus, valveCmd, pumpCmd);
    }

    // Simple demo scenarios for testing
    public static void main(String[] args) {
        // Scenario 1: Normal operation
        EsdResult normal = evaluateEsd(
                new double[] { 75.0, 76.5, 74.2 },
                new double[] { 10.0, 12.0, 11.5 },
                false);
        System.out.println("Normal scenario: " + normal);

        // Scenario 2: High pressure on at least two sensors
        EsdResult highPressure = evaluateEsd(
                new double[] { 95.0, 96.0, 70.0 },
                new double[] { 12.0, 11.0, 10.5 },
                false);
        System.out.println("High pressure scenario: " + highPressure);

        // Scenario 3: High H2S leak detected
        EsdResult gasLeak = evaluateEsd(
                new double[] { 70.0, 72.0, 71.5 },
                new double[] { 60.0, 55.0, 40.0 },
                false);
        System.out.println("Gas leak scenario: " + gasLeak);

        // Scenario 4: Flame detected in furnace
        EsdResult flame = evaluateEsd(
                new double[] { 70.0, 69.5, 71.0 },
                new double[] { 10.0, 9.5, 10.0 },
                true);
        System.out.println("Flame scenario: " + flame);
    }
}