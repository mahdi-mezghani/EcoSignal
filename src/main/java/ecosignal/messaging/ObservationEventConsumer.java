
package ecosignal.messaging;

import org.apache.activemq.ActiveMQConnectionFactory;

import javax.jms.*;

public class ObservationEventConsumer {

    public static void main(String[] args) throws JMSException {

        ConnectionFactory factory =
                new ActiveMQConnectionFactory(
                        "tcp://localhost:61616"
                );

        try (Connection connection = factory.createConnection();
             Session session = connection.createSession(
                     false, Session.AUTO_ACKNOWLEDGE)) {

            Queue queue = session.createQueue("observation.events");

            MessageConsumer consumer = session.createConsumer(queue);

            connection.start();

            System.out.println("Waiting for observation events...");

            while (true) {
                Message message = consumer.receive();

                if (message instanceof TextMessage) {
                    System.out.println(
                            "Received: " +
                                    ((TextMessage) message).getText()
                    );
                }
            }
        }
    }
}
