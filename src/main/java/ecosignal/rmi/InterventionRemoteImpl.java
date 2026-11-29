package ecosignal.rmi;

import ecosignal.domain.Intervention;
import ecosignal.service.InterventionService;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.sql.SQLException;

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
    public void assignAgent(Long interventionId, Long agentId)
            throws RemoteException {
        try {
            service.assignAgent(interventionId, agentId);
        } catch (SQLException | IllegalArgumentException
                 | IllegalStateException e) {
            throw new RemoteException("Could not assign agent.", e);
        }
    }
}