package ecosignal.rmi;

import ecosignal.domain.Incident;
import ecosignal.domain.IncidentStatus;
import java.rmi.Remote;
import java.rmi.RemoteException;

public interface IncidentRemote extends Remote {

    Incident createIncident(Incident incident) throws RemoteException;

    void associateObservation(Long incidentId, Long observationId)
            throws RemoteException;

    void updateStatus(Long incidentId, IncidentStatus status)
            throws RemoteException;
}