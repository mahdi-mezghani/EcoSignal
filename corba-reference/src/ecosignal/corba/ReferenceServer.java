
package ecosignal.corba;

import org.omg.CORBA.ORB;
import org.omg.PortableServer.POA;
import org.omg.PortableServer.POAHelper;
import org.omg.CosNaming.NamingContextExt;
import org.omg.CosNaming.NamingContextExtHelper;

public class ReferenceServer {

    public static void main(String[] args) throws Exception {

        ORB orb = ORB.init(args, null);

        POA rootPOA = POAHelper.narrow(
                orb.resolve_initial_references("RootPOA")
        );

        rootPOA.the_POAManager().activate();

        ReferenceServiceImpl service = new ReferenceServiceImpl();

        org.omg.CORBA.Object reference =
                rootPOA.servant_to_reference(service);

        NamingContextExt namingContext = NamingContextExtHelper.narrow(
                orb.resolve_initial_references("NameService")
        );

        namingContext.rebind(
                namingContext.to_name("ReferenceService"),
                reference
        );

        System.out.println("CORBA Reference Service is running.");

        orb.run();
    }
}
