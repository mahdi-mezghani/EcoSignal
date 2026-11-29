package ecosignal.rmi;

import ecosignal.domain.Intervention;
import java.rmi.Remote;
import java.rmi.RemoteException;

public interface InterventionRemote extends Remote {

    Intervention createIntervention(Intervention intervention)
            throws RemoteException;

    void assignAgent(Long interventionId, Long agentId)
            throws RemoteException;
}