package ecosignal.messaging;

public class MessagingTest {

    public static void main(String[] args) throws Exception {

        ObservationEventPublisher publisher =
                new ObservationEventPublisher();

        publisher.publish(42L);

        System.out.println("Test event published.");
    }
}