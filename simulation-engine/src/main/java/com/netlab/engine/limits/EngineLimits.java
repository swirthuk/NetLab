package com.netlab.engine.limits;

/**
 * Ограничения ресурсов симуляции. Значения проверяются при создании,
 * чтобы некорректная конфигурация не приводила к неконтролируемой работе движка.
 *
 * <p>Модуль не зависит от Spring, JPA, Jackson и сетевых библиотек.</p>
 */
public record EngineLimits(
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

    public static final int MAX_CHANNEL_DELAY_MILLIS_LIMIT = 60_000;
    public static final int MAX_PING_PROBES_LIMIT = 20;
    public static final int MAX_TRACERT_HOPS_LIMIT = 30;

    public EngineLimits {
        requirePositive("maxDevicesPerProject", maxDevicesPerProject);
        requirePositive("maxChannelsPerProject", maxChannelsPerProject);
        requirePositive("maxInterfacesPerDevice", maxInterfacesPerDevice);
        requireNonNegative("maxStaticRoutesPerDevice", maxStaticRoutesPerDevice);

        requireNonNegative("minChannelDelayMillis", minChannelDelayMillis);
        if (maxChannelDelayMillis < minChannelDelayMillis) {
            throw new IllegalArgumentException(
                    "maxChannelDelayMillis must be greater than or equal to minChannelDelayMillis, but was "
                            + maxChannelDelayMillis);
        }
        if (maxChannelDelayMillis > MAX_CHANNEL_DELAY_MILLIS_LIMIT) {
            throw new IllegalArgumentException(
                    "maxChannelDelayMillis must not exceed " + MAX_CHANNEL_DELAY_MILLIS_LIMIT
                            + ", but was " + maxChannelDelayMillis);
        }

        requirePositive("maxEventsPerSimulation", maxEventsPerSimulation);
        requirePositive("maxEventsInQueue", maxEventsInQueue);
        requirePositive("maxEventsPerAdvance", maxEventsPerAdvance);
        if (maxEventsInQueue > maxEventsPerSimulation) {
            throw new IllegalArgumentException(
                    "maxEventsInQueue must not exceed maxEventsPerSimulation, but was " + maxEventsInQueue);
        }
        if (maxEventsPerAdvance > maxEventsInQueue) {
            throw new IllegalArgumentException(
                    "maxEventsPerAdvance must not exceed maxEventsInQueue, but was " + maxEventsPerAdvance);
        }

        requirePositive("maxArpPendingPerTarget", maxArpPendingPerTarget);
        requirePositive("maxArpPendingPerInterface", maxArpPendingPerInterface);
        if (maxArpPendingPerInterface < maxArpPendingPerTarget) {
            throw new IllegalArgumentException(
                    "maxArpPendingPerInterface must be greater than or equal to maxArpPendingPerTarget, but was "
                            + maxArpPendingPerInterface);
        }
        requirePositive("maxArpRetries", maxArpRetries);

        requirePositive("maxActiveDiagnosticsPerDevice", maxActiveDiagnosticsPerDevice);
        requirePositive("maxActiveDiagnosticsPerSession", maxActiveDiagnosticsPerSession);
        if (maxActiveDiagnosticsPerSession < maxActiveDiagnosticsPerDevice) {
            throw new IllegalArgumentException(
                    "maxActiveDiagnosticsPerSession must be greater than or equal to maxActiveDiagnosticsPerDevice, but was "
                            + maxActiveDiagnosticsPerSession);
        }

        validateRange("minPingProbes", "maxPingProbes", minPingProbes, maxPingProbes, MAX_PING_PROBES_LIMIT);
        validateRange("minTracertHops", "maxTracertHops", minTracertHops, maxTracertHops, MAX_TRACERT_HOPS_LIMIT);
    }

    /** Начальные значения из архитектурной документации. */
    public static EngineLimits defaults() {
        return new EngineLimits(
                100,
                200,
                16,
                64,
                0,
                60_000,
                100_000,
                10_000,
                200,
                8,
                32,
                3,
                1,
                16,
                1,
                20,
                1,
                30
        );
    }

    private static void validateRange(String minName, String maxName, int min, int max, int upperLimit) {
        if (min < 1) {
            throw new IllegalArgumentException(minName + " must be greater than 0, but was " + min);
        }
        if (max < min) {
            throw new IllegalArgumentException(
                    maxName + " must be greater than or equal to " + minName + ", but was " + max);
        }
        if (max > upperLimit) {
            throw new IllegalArgumentException(
                    maxName + " must not exceed " + upperLimit + ", but was " + max);
        }
    }

    private static void requirePositive(String name, long value) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be greater than 0, but was " + value);
        }
    }

    private static void requireNonNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, but was " + value);
        }
    }
}
