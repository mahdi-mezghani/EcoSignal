package ecosignal.rmi;

import ecosignal.domain.Intervention;
import ecosignal.domain.InterventionStatus;
import ecosignal.service.InterventionService;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.sql.SQLException;
import java.util.List;

public class InterventionRemoteImpl extends UnicastRemoteObject
        implements InterventionRemote {

    private final InterventionService service;

    public InterventionRemoteImpl() throws RemoteException {
        super(1102);
        service = new InterventionService();
    }

    @Override
    public Intervention createIntervention(Intervention intervention)
            throws RemoteException {
        try {
            return service.createIntervention(intervention);
        } catch (SQLException | IllegalArgumentException e) {
            throw new RemoteException("Could not create intervention.", e);
        }
    }

    @Override
    public List<Intervention> getAllInterventions() throws RemoteException {
        try {
            return service.getAllInterventions();
        } catch (SQLException e) {
            throw new RemoteException("Could not retrieve interventions.", e);
        }
    }

    @Override
    public void assignAgent(Long interventionId, Long agentId)
            throws RemoteException {
        try {
            service.assignAgent(interventionId, agentId);
        } catch (SQLException | IllegalArgumentException
                 | IllegalStateException e) {
            throw new RemoteException("Could not assign agent.", e);
        }
    }

    @Override
    public void updateStatus(Long interventionId, InterventionStatus status)
            throws RemoteException {
        try {
            service.updateStatus(interventionId, status);
        } catch (SQLException | IllegalArgumentException
                 | IllegalStateException e) {
            throw new RemoteException(
                    "Could not update intervention status.",
                    e
            );
        }
    }
}