package ecosignal.rmi;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import ecosignal.domain.Observation;
import java.util.List;

public class ObservationRemoteClient {

    public static void main(String[] args) {

        try {
            String serverAddress = "127.0.0.1";

            Registry registry = LocateRegistry.getRegistry(
                    serverAddress, 1099
            );

            ObservationRemote service =
                    (ObservationRemote) registry.lookup("ObservationService");

            System.out.println("Connected to EcoSignal server!");
            System.out.println("Remote service found successfully.");

            List<Observation> observations =
                    service.getObservationsByUser(1L);

            for (Observation observation : observations) {
                System.out.println(
                        observation.getId() + " - "
                                + observation.getCategory() + " - "
                                + observation.getDescription()
                );
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}