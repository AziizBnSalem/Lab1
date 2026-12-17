package edu.campus.library.cdi;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import java.time.Clock;

/** Producer for a class we do not own (Chapter 2, 3.4). Tests can swap it for a fixed Clock. */
@ApplicationScoped
public class ClockProducer {

    @Produces
    Clock systemClock() { return Clock.systemUTC(); }
}
