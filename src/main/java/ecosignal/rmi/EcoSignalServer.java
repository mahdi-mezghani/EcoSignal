package ecosignal.rmi;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class EcoSignalServer {

    public static void main(String[] args) {

        try {
            Registry registry = LocateRegistry.createRegistry(1099);

            registry.rebind(
                    "ObservationService", new ObservationRemoteImpl()
            );

            registry.rebind(
                    "IncidentService", new IncidentRemoteImpl()
            );

            registry.rebind(
                    "InterventionService", new InterventionRemoteImpl()
            );

            registry.rebind(
                    "EvidenceService", new EvidenceRemoteImpl()
            );

            System.out.println("EcoSignal RMI Server started.");
            System.out.println("All remote services registered.");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}