package com.vitta.vittaBackend.shared;

import com.vitta.vittaBackend.config.ClockConfig;

import java.time.Clock;
import java.time.LocalDateTime;

/** Relógio fixo dos testes de service. */
public final class TestClock {

    /** "Agora" nos testes: 15/12/2026 às 10:30 em Brasília. */
    public static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 30);
    public static final Clock CLOCK = Clock.fixed(NOW.atZone(ClockConfig.ZONE).toInstant(), ClockConfig.ZONE);

    private TestClock() {
    }
}
