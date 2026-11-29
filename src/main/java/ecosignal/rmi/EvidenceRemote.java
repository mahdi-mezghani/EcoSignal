package ecosignal.rmi;

import ecosignal.domain.Evidence;
import java.rmi.Remote;
import java.rmi.RemoteException;

public interface EvidenceRemote extends Remote {

    Evidence submitEvidence(Evidence evidence) throws RemoteException;

    void reviewEvidence(
            Long evidenceId,
            Long reviewerId,
            boolean approved,
            String comment
    ) throws RemoteException;
}