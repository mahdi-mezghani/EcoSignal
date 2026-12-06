package ecosignal.rmi;

import ecosignal.domain.Observation;
import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

public interface ObservationRemote extends Remote {

    Observation submitObservation(Observation observation)
            throws RemoteException;

    List<Observation> getObservationsByUser(Long userId)
            throws RemoteException;

    List<Observation> getUnassociatedObservations()
            throws RemoteException;
}