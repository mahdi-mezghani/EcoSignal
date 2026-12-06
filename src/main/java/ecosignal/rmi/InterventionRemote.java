package ecosignal.rmi;

import ecosignal.domain.Intervention;
import ecosignal.domain.InterventionStatus;
import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

public interface InterventionRemote extends Remote {

    Intervention createIntervention(Intervention intervention)
            throws RemoteException;

    List<Intervention> getAllInterventions() throws RemoteException;

    void assignAgent(Long interventionId, Long agentId)
            throws RemoteException;

    void updateStatus(Long interventionId, InterventionStatus status)
            throws RemoteException;
}