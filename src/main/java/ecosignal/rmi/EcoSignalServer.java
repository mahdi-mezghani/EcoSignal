
package ecosignal.rmi;

import javax.naming.Context;
import java.rmi.registry.LocateRegistry;

public class EcoSignalServer {

    public static void main(String[] args) throws Exception {

        // Start the RMI registry
        LocateRegistry.createRegistry(1099);

        // Connect to it through JNDI
        Context context = JndiUtil.createContext("localhost", 1099);

        // Register remote services
        context.rebind("ObservationService",
                new ObservationRemoteImpl());

        context.rebind("IncidentService",
                new IncidentRemoteImpl());

        context.rebind("InterventionService",
                new InterventionRemoteImpl());

        context.rebind("EvidenceService",
                new EvidenceRemoteImpl());

        System.out.println("EcoSignal server started.");
        System.out.println("Services registered through JNDI.");
        // Keep the server process alive.
        new java.util.concurrent.CountDownLatch(1).await();
    }
}
