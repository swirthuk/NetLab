package com.netlab.engine.limits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EngineLimitsTest {

    @Test
    void defaultsMatchDocumentedValues() {
        EngineLimits limits = EngineLimits.defaults();

        assertEquals(100, limits.maxDevicesPerProject());
        assertEquals(200, limits.maxChannelsPerProject());
        assertEquals(16, limits.maxInterfacesPerDevice());
        assertEquals(64, limits.maxStaticRoutesPerDevice());
        assertEquals(0, limits.minChannelDelayMillis());
        assertEquals(60_000, limits.maxChannelDelayMillis());
        assertEquals(100_000, limits.maxEventsPerSimulation());
        assertEquals(10_000, limits.maxEventsInQueue());
        assertEquals(200, limits.maxEventsPerAdvance());
        assertEquals(8, limits.maxArpPendingPerTarget());
        assertEquals(32, limits.maxArpPendingPerInterface());
        assertEquals(3, limits.maxArpRetries());
        assertEquals(1, limits.maxActiveDiagnosticsPerDevice());
        assertEquals(16, limits.maxActiveDiagnosticsPerSession());
        assertEquals(1, limits.minPingProbes());
        assertEquals(20, limits.maxPingProbes());
        assertEquals(1, limits.minTracertHops());
        assertEquals(30, limits.maxTracertHops());
    }

    @Test
    void acceptsCustomValuesAtTheBoundaries() {
        EngineLimits limits = new EngineLimits(
                1,
                1,
                1,
                0,
                0,
                60_000,
                10,
                10,
                10,
                1,
                1,
                1,
                1,
                1,
                1,
                20,
                1,
                30
        );

        assertEquals(60_000, limits.maxChannelDelayMillis());
        assertEquals(20, limits.maxPingProbes());
        assertEquals(30, limits.maxTracertHops());
    }

    @Test
    void rejectsNonPositiveDeviceLimit() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> defaultsWith(0, 200, 16, 64, 0, 60_000, 100_000, 10_000, 200,
                        8, 32, 3, 1, 16, 1, 20, 1, 30));

        assertTrue(error.getMessage().contains("maxDevicesPerProject"));
    }

    @Test
    void rejectsNegativeStaticRouteLimit() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> defaultsWith(100, 200, 16, -1, 0, 60_000, 100_000, 10_000, 200,
                        8, 32, 3, 1, 16, 1, 20, 1, 30));

        assertTrue(error.getMessage().contains("maxStaticRoutesPerDevice"));
    }

    @Test
    void rejectsInvertedChannelDelayRange() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> defaultsWith(100, 200, 16, 64, 20, 10, 100_000, 10_000, 200,
                        8, 32, 3, 1, 16, 1, 20, 1, 30));

        assertTrue(error.getMessage().contains("maxChannelDelayMillis"));
    }

    @Test
    void rejectsChannelDelayAboveDocumentedMaximum() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> defaultsWith(100, 200, 16, 64, 0, 60_001, 100_000, 10_000, 200,
                        8, 32, 3, 1, 16, 1, 20, 1, 30));

        assertTrue(error.getMessage().contains("60000"));
    }

    @Test
    void rejectsQueueLargerThanTotalEventBudget() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> defaultsWith(100, 200, 16, 64, 0, 60_000, 100, 101, 10,
                        8, 32, 3, 1, 16, 1, 20, 1, 30));

        assertTrue(error.getMessage().contains("maxEventsInQueue"));
    }

    @Test
    void rejectsAdvanceBatchLargerThanQueue() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> defaultsWith(100, 200, 16, 64, 0, 60_000, 100_000, 10_000, 10_001,
                        8, 32, 3, 1, 16, 1, 20, 1, 30));

        assertTrue(error.getMessage().contains("maxEventsPerAdvance"));
    }

    @Test
    void rejectsInterfaceArpLimitBelowTargetLimit() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> defaultsWith(100, 200, 16, 64, 0, 60_000, 100_000, 10_000, 200,
                        8, 7, 3, 1, 16, 1, 20, 1, 30));

        assertTrue(error.getMessage().contains("maxArpPendingPerInterface"));
    }

    @Test
    void rejectsSessionDiagnosticLimitBelowDeviceLimit() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> defaultsWith(100, 200, 16, 64, 0, 60_000, 100_000, 10_000, 200,
                        8, 32, 3, 2, 1, 1, 20, 1, 30));

        assertTrue(error.getMessage().contains("maxActiveDiagnosticsPerSession"));
    }

    @Test
    void rejectsPingProbeCountAboveProtocolLimit() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> defaultsWith(100, 200, 16, 64, 0, 60_000, 100_000, 10_000, 200,
                        8, 32, 3, 1, 16, 1, 21, 1, 30));

        assertTrue(error.getMessage().contains("maxPingProbes"));
    }

    @Test
    void rejectsTracertHopCountAboveProtocolLimit() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> defaultsWith(100, 200, 16, 64, 0, 60_000, 100_000, 10_000, 200,
                        8, 32, 3, 1, 16, 1, 20, 1, 31));

        assertTrue(error.getMessage().contains("maxTracertHops"));
    }

    @Test
    void rejectsZeroPingProbes() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> defaultsWith(100, 200, 16, 64, 0, 60_000, 100_000, 10_000, 200,
                        8, 32, 3, 1, 16, 0, 20, 1, 30));

        assertTrue(error.getMessage().contains("minPingProbes"));
    }

    private static EngineLimits defaultsWith(
            int maxDevicesPerProject,
            int maxChannelsPerProject,
            int maxInterfacesPerDevice,
            int maxStaticRoutesPerDevice,
            int minChannelDelayMillis,
            int maxChannelDelayMillis,
            long maxEventsPerSimulation,
            int maxEventsInQueue,
            int maxEventsPerAdvance,
            int maxArpPendingPerTarget,
            int maxArpPendingPerInterface,
            int maxArpRetries,
            int maxActiveDiagnosticsPerDevice,
            int maxActiveDiagnosticsPerSession,
            int minPingProbes,
            int maxPingProbes,
            int minTracertHops,
            int maxTracertHops
    ) {
        return new EngineLimits(
                maxDevicesPerProject,
                maxChannelsPerProject,
                maxInterfacesPerDevice,
                maxStaticRoutesPerDevice,
                minChannelDelayMillis,
                maxChannelDelayMillis,
                maxEventsPerSimulation,
                maxEventsInQueue,
                maxEventsPerAdvance,
                maxArpPendingPerTarget,
                maxArpPendingPerInterface,
                maxArpRetries,
                maxActiveDiagnosticsPerDevice,
                maxActiveDiagnosticsPerSession,
                minPingProbes,
                maxPingProbes,
                minTracertHops,
                maxTracertHops
        );
    }
}
