package ecosignal.rmi;

import ecosignal.domain.Incident;
import ecosignal.domain.IncidentStatus;
import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

public interface IncidentRemote extends Remote {

    Incident createIncident(Incident incident) throws RemoteException;

    void associateObservation(Long incidentId, Long observationId)
            throws RemoteException;

    void updateStatus(Long incidentId, IncidentStatus status)
            throws RemoteException;

    List<Incident> getAllIncidentsWithObservations()
            throws RemoteException;
}