package ecosignal.rmi;

import ecosignal.domain.Incident;
import ecosignal.domain.IncidentStatus;
import ecosignal.service.IncidentService;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.sql.SQLException;
import java.util.List;

public class IncidentRemoteImpl extends UnicastRemoteObject
        implements IncidentRemote {

    private final IncidentService service;

    public IncidentRemoteImpl() throws RemoteException {
        super(1101);
        service = new IncidentService();
    }

    @Override
    public Incident createIncident(Incident incident) throws RemoteException {
        try {
            return service.createIncident(incident);
        } catch (SQLException | IllegalArgumentException e) {
            throw new RemoteException("Could not create incident.", e);
        }
    }

    @Override
    public void associateObservation(Long incidentId, Long observationId)
            throws RemoteException {
        try {
            service.associateObservation(incidentId, observationId);
        } catch (SQLException | IllegalArgumentException
                 | IllegalStateException e) {
            throw new RemoteException("Could not associate observation.", e);
        }
    }

    @Override
    public void updateStatus(Long incidentId, IncidentStatus status)
            throws RemoteException {
        try {
            service.updateStatus(incidentId, status);
        } catch (SQLException | IllegalArgumentException
                 | IllegalStateException e) {
            throw new RemoteException("Could not update incident status.", e);
        }
    }

    @Override
    public List<Incident> getAllIncidentsWithObservations()
            throws RemoteException {
        try {
            return service.getAllIncidentsWithObservations();
        } catch (SQLException | IllegalArgumentException e) {
            throw new RemoteException(
                    "Could not retrieve incidents with observations.",
                    e
            );
        }
    }
}