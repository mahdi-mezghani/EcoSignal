package ecosignal.rmi;

import ecosignal.domain.Evidence;
import ecosignal.service.EvidenceService;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.sql.SQLException;

public class EvidenceRemoteImpl extends UnicastRemoteObject
        implements EvidenceRemote {

    private final EvidenceService service;

    public EvidenceRemoteImpl() throws RemoteException {
        super(1103);
        service = new EvidenceService();
    }

    @Override
    public Evidence submitEvidence(Evidence evidence) throws RemoteException {
        try {
            return service.submitEvidence(evidence);
        } catch (SQLException | IllegalArgumentException e) {
            throw new RemoteException("Could not submit evidence.", e);
        }
    }

    @Override
    public void reviewEvidence(
            Long evidenceId,
            Long reviewerId,
            boolean approved,
            String comment
    ) throws RemoteException {
        try {
            service.reviewEvidence(evidenceId, reviewerId, approved, comment);
        } catch (SQLException | IllegalArgumentException
                 | IllegalStateException e) {
            throw new RemoteException("Could not review evidence.", e);
        }
    }
}