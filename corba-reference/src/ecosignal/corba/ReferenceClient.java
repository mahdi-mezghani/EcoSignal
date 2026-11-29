
package ecosignal.corba;

import org.omg.CORBA.ORB;
import org.omg.CosNaming.NamingContextExt;
import org.omg.CosNaming.NamingContextExtHelper;

public class ReferenceClient {

    public static void main(String[] args) throws Exception {

        ORB orb = ORB.init(args, null);

        NamingContextExt namingContext = NamingContextExtHelper.narrow(
                orb.resolve_initial_references("NameService")
        );

        ReferenceService service = ReferenceServiceHelper.narrow(
                namingContext.resolve_str("ReferenceService")
        );

        String[] categories = service.getObservationCategories();

        System.out.println("Available observation categories:");

        for (String category : categories) {
            System.out.println("- " + category);
        }
    }
}
