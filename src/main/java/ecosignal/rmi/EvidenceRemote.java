package ecosignal.rmi;

import ecosignal.domain.Evidence;
import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

public interface EvidenceRemote extends Remote {

    List<Evidence> getEvidenceByInterventionId(Long interventionId)
            throws RemoteException;

    Evidence submitEvidence(Evidence evidence) throws RemoteException;

    void reviewEvidence(
            Long evidenceId,
            Long reviewerId,
            boolean approved,
            String comment
    ) throws RemoteException;
}