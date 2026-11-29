package ecosignal.rmi;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import ecosignal.domain.Observation;

import javax.naming.Context;
import java.util.List;

public class ObservationRemoteClient {

    public static void main(String[] args) {

        try {
            String serverAddress = "127.0.0.1";

            Context context = JndiUtil.createContext("127.0.0.1", 1099);

            ObservationRemote service =
                    (ObservationRemote) context.lookup("ObservationService");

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