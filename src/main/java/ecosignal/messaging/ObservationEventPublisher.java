
package ecosignal.messaging;

import org.apache.activemq.ActiveMQConnectionFactory;

import javax.jms.*;

public class ObservationEventPublisher {

    private static final String BROKER_URL =
            "tcp://localhost:61616";

    public void publish(Long observationId) throws JMSException {

        ConnectionFactory factory =
                new ActiveMQConnectionFactory(BROKER_URL);

        try (Connection connection = factory.createConnection();
             Session session = connection.createSession(
                     false, Session.AUTO_ACKNOWLEDGE)) {

            Queue queue = session.createQueue("observation.events");

            try (MessageProducer producer = session.createProducer(queue)) {

                TextMessage message = session.createTextMessage(
                        "Observation submitted. ID: " + observationId
                );

                producer.send(message);
            }
        }
    }
}
