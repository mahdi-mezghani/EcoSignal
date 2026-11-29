
package ecosignal.rmi;

import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import java.util.Hashtable;

public class JndiUtil {

    public static Context createContext(String host, int port)
            throws NamingException {

        Hashtable<String, String> environment = new Hashtable<>();

        environment.put(
                Context.INITIAL_CONTEXT_FACTORY,
                "com.sun.jndi.rmi.registry.RegistryContextFactory"
        );

        environment.put(
                Context.PROVIDER_URL,
                "rmi://" + host + ":" + port
        );

        return new InitialContext(environment);
    }
}
