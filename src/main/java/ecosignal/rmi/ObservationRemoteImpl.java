package ecosignal.rmi;

import ecosignal.domain.Observation;
import ecosignal.service.ObservationService;

import javax.jms.JMSException;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.sql.SQLException;
import java.util.List;

public class ObservationRemoteImpl
        extends UnicastRemoteObject
        implements ObservationRemote {

    private final ObservationService observationService;

    public ObservationRemoteImpl() throws RemoteException {
        super(1100);
        this.observationService = new ObservationService();
    }

    @Override
    public Observation submitObservation(Observation observation)
            throws RemoteException {

        try {
            return observationService.submitObservation(observation);
        } catch (SQLException | IllegalArgumentException e) {
            throw new RemoteException("Could not submit observation.", e);
        } catch (JMSException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public List<Observation> getObservationsByUser(Long userId)
            throws RemoteException {

        try {
            return observationService.getObservationsByUser(userId);
        } catch (SQLException | IllegalArgumentException e) {
            throw new RemoteException("Could not retrieve observations.", e);
        }
    }

    @Override
    public List<Observation> getUnassociatedObservations()
            throws RemoteException {

        try {
            return observationService.getUnassociatedObservations();
        } catch (SQLException | IllegalArgumentException e) {
            throw new RemoteException(
                    "Could not retrieve unassociated observations.",
                    e
            );
        }
    }
}