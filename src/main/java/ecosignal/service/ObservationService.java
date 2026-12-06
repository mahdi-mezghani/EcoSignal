package ecosignal.service;

import ecosignal.domain.Observation;
import ecosignal.messaging.ObservationEventPublisher;
import ecosignal.persistence.ObservationRepository;
import ecosignal.persistence.UserRepository;

import javax.jms.JMSException;
import java.sql.SQLException;
import java.util.List;

public class ObservationService {

    private final ObservationEventPublisher eventPublisher =
            new ObservationEventPublisher();

    private final ObservationRepository observationRepository;
    private final UserRepository userRepository;

    public ObservationService() {
        this.observationRepository = new ObservationRepository();
        this.userRepository = new UserRepository();
    }

    public Observation submitObservation(Observation observation)
            throws SQLException, JMSException {

        if (observation == null) {
            throw new IllegalArgumentException("Observation cannot be null.");
        }

        if (userRepository.findById(observation.getUserId()).isEmpty()) {
            throw new IllegalArgumentException("Reporting user does not exist.");
        }

        Observation saved = observationRepository.save(observation);

        eventPublisher.publish(saved.getId());

        return saved;

    }

    public List<Observation> getObservationsByUser(Long userId)
            throws SQLException {

        if (userRepository.findById(userId).isEmpty()) {
            throw new IllegalArgumentException("User does not exist.");
        }

        return observationRepository.findByUserId(userId);
    }

    public List<Observation> getUnassociatedObservations()
            throws SQLException {
        return observationRepository.findUnassociated();
    }
}