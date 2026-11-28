package com.etutor.booking;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class BookingPriceTest {
    @Test
    void proratesAndRoundsAtHalfPaiseWithoutFloatingPoint() {
        assertThat(BookingService.sessionPrice(42575, 30)).isEqualTo(21288);
        assertThat(BookingService.sessionPrice(42575, 60)).isEqualTo(42575);
        assertThat(BookingService.sessionPrice(10000000, 120)).isEqualTo(20000000);
    }
}
