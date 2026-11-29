package ecosignal.domain;


import org.junit.jupiter.api.Test;

import static ecosignal.domain.IncidentStatus.*;
import static ecosignal.domain.ObservationCategory.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class IncidentTest {
    @Test
    void shouldTransitionFromReportedToUnderReview() {
        // Arrange
        Incident incident = new Incident(WASTE_ACCUMULATION);
        // Act
        incident.transitionTo(UNDER_REVIEW);
        // Assert
        assertEquals(UNDER_REVIEW,incident.getStatus());
    }
}