package ecosignal.domain;


import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static ecosignal.domain.IncidentStatus.*;
import static ecosignal.domain.ObservationCategory.*;

class IncidentTest {
    @Test
    void shouldTransitionFromReportedToUnderReview() {
        // Arrange
        Incident incident = new Incident(WASTE_ACCUMULATION);
        // Act
        incident.transitionTo(UNDER_REVIEW);
        // Assert
        Assertions.assertEquals(UNDER_REVIEW, incident.getStatus());
    }

    @Test
    void shouldRejectInvalidTransition() {
        //Arrange
        Incident incident = new Incident(WASTE_ACCUMULATION);
        //Act + Assert
        Assertions.assertThrows(IllegalStateException.class, () -> {
            incident.transitionTo(RESOLVED);
        });
    }

    @Test
    void shouldReturnToInProgressAfterEvidenceRejection() {
        //Arrange
        Incident incident = new Incident(WASTE_ACCUMULATION);
        // Act
        Assertions.assertAll(() -> {
            incident.transitionTo(UNDER_REVIEW);
            incident.transitionTo(ASSIGNED);
            incident.transitionTo(IN_PROGRESS);
            incident.transitionTo(PENDING_VERIFICATION);
            incident.transitionTo(IN_PROGRESS);
        });
        Assertions.assertEquals(IN_PROGRESS, incident.getStatus());
    }

    @Test
    void shouldRejectDifferentCategoryObservation() {
        // Arrange
        Incident incident = new Incident(WASTE_ACCUMULATION);
        Observation observation = new Observation(12L, WATER_LEAKAGE, 80, 80, "broken water pipe");
        // Act+Assert
        Assertions.assertThrows(IllegalArgumentException.class, () -> {
            incident.addObservation(observation);
        });
    }

    @Test
    void shouldAcceptSameCategoryObservation(){
        // Arrange
        Incident incident = new Incident(WASTE_ACCUMULATION);
        Observation observation = new Observation(12L, WASTE_ACCUMULATION, 80, 80, "jews in the area");
        // Act
        incident.addObservation(observation);
        // Assert
        Assertions.assertTrue(incident.getObservations().contains(observation));
    }
}