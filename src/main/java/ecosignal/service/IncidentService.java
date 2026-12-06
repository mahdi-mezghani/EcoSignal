package ecosignal.service;

import ecosignal.domain.Incident;
import ecosignal.domain.IncidentStatus;
import ecosignal.domain.Observation;
import ecosignal.persistence.IncidentRepository;
import ecosignal.persistence.ObservationRepository;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class IncidentService {

    private final IncidentRepository incidentRepository;
    private final ObservationRepository observationRepository;

    public IncidentService() {
        this.incidentRepository = new IncidentRepository();
        this.observationRepository = new ObservationRepository();
    }

    public Incident createIncident(Incident incident) throws SQLException {

        if (incident == null) {
            throw new IllegalArgumentException("Incident cannot be null.");
        }

        return incidentRepository.save(incident);
    }

    public List<Incident> getAllIncidentsWithObservations()
            throws SQLException {
        return incidentRepository.findAllWithObservations();
    }

    public void associateObservation(Long incidentId, Long observationId)
            throws SQLException {

        Optional<Incident> incidentOptional =
                incidentRepository.findById(incidentId);

        Optional<Observation> observationOptional =
                observationRepository.findById(observationId);

        if (incidentOptional.isEmpty() || observationOptional.isEmpty()) {
            throw new IllegalArgumentException(
                    "Incident or observation does not exist."
            );
        }

        Incident incident = incidentOptional.get();
        Observation observation = observationOptional.get();

        if (incident.getCategory() != observation.getCategory()) {
            throw new IllegalArgumentException(
                    "Observation and incident categories must match."
            );
        }

        incident.addObservation(observation);

        boolean associated = incidentRepository.associateObservation(
                incidentId, observationId
        );

        if (!associated) {
            throw new IllegalStateException(
                    "Observation is already associated with an incident."
            );
        }
    }

    public void updateStatus(Long incidentId, IncidentStatus newStatus)
            throws SQLException {

        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Incident does not exist.")
                );

        incident.transitionTo(newStatus);

        incidentRepository.updateStatus(incidentId, newStatus);
    }
}