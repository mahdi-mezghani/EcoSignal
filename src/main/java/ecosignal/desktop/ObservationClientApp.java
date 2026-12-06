package ecosignal.desktop;

import ecosignal.rmi.EvidenceRemote;
import ecosignal.rmi.IncidentRemote;
import ecosignal.rmi.InterventionRemote;
import ecosignal.rmi.JndiUtil;
import ecosignal.rmi.ObservationRemote;

import javax.naming.Context;
import javax.naming.NamingException;
import javax.swing.*;
import java.awt.*;
import java.util.concurrent.ExecutionException;

public class ObservationClientApp extends JFrame {

    public ObservationClientApp() {
        initializeFrame();
        setContentPane(createStartupPanel());
        startObservationServiceLookup();
    }

    public ObservationClientApp(ObservationRemote observationService) {
        initializeFrame();
        initializeInterface(new StartupServices(
                observationService,
                null,
                "The IncidentRemote stub was not supplied.",
                null,
                "The InterventionRemote stub was not supplied.",
                null,
                "The EvidenceRemote stub was not supplied."
        ));
    }

    private void initializeFrame() {
        setTitle("EcoSignal");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 650);
        setMinimumSize(new Dimension(720, 520));
        setLocationRelativeTo(null);
    }

    private void initializeInterface(StartupServices services) {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab(
                "Observations",
                new ObservationPanel(services.observationService())
        );
        tabs.addTab("Incidents", services.incidentService() == null
                ? createUnavailableServicePanel(
                        "Incident",
                        services.incidentUnavailableReason()
                )
                : new IncidentPanel(
                        services.incidentService(),
                        services.observationService()
                ));
        tabs.addTab(
                "Interventions",
                services.interventionService() == null
                        ? createUnavailableServicePanel(
                                "Intervention",
                                services.interventionUnavailableReason()
                        )
                        : new InterventionPanel(
                                services.interventionService(),
                                services.incidentService(),
                                services.incidentUnavailableReason()
                        )
        );
        tabs.addTab("Evidence", createEvidenceTab(services));

        setContentPane(tabs);
        revalidate();
        repaint();
    }

    private void startObservationServiceLookup() {
        new SwingWorker<StartupServices, Void>() {
            @Override
            protected StartupServices doInBackground() throws Exception {
                return lookupServices();
            }

            @Override
            protected void done() {
                try {
                    initializeInterface(get());
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    showConnectionError(exception);
                    dispose();
                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause();
                    showConnectionError(cause instanceof Exception causeException
                            ? causeException
                            : exception);
                    dispose();
                }
            }
        }.execute();
    }

    private static StartupServices lookupServices()
            throws NamingException {
        Context context = JndiUtil.createContext("localhost", 1099);
        try {
            ObservationRemote observationService =
                    (ObservationRemote) context.lookup("ObservationService");
            IncidentRemote incidentService = null;
            String incidentUnavailableReason = null;
            try {
                incidentService =
                        (IncidentRemote) context.lookup("IncidentService");
            } catch (NamingException | ClassCastException
                     | SecurityException exception) {
                incidentUnavailableReason = exception.toString();
            }
            InterventionRemote interventionService = null;
            String interventionUnavailableReason = null;
            try {
                interventionService =
                        (InterventionRemote) context.lookup("InterventionService");
            } catch (NamingException | ClassCastException
                     | SecurityException exception) {
                interventionUnavailableReason = exception.toString();
            }
            EvidenceRemote evidenceService = null;
            String evidenceUnavailableReason = null;
            try {
                evidenceService =
                        (EvidenceRemote) context.lookup("EvidenceService");
            } catch (NamingException | ClassCastException
                     | SecurityException exception) {
                evidenceUnavailableReason = exception.toString();
            }
            return new StartupServices(
                    observationService,
                    incidentService,
                    incidentUnavailableReason,
                    interventionService,
                    interventionUnavailableReason,
                    evidenceService,
                    evidenceUnavailableReason
            );
        } finally {
            context.close();
        }
    }

    private static JPanel createEvidenceTab(StartupServices services) {
        String unavailableReason = null;
        if (services.evidenceService() == null) {
            unavailableReason = "Evidence service: "
                    + reasonOrFallback(
                            services.evidenceUnavailableReason(),
                            "Evidence lookup did not provide a stub."
                    );
        }
        if (services.interventionService() == null) {
            String interventionReason = "Intervention service: "
                    + reasonOrFallback(
                            services.interventionUnavailableReason(),
                            "Intervention lookup did not provide a stub."
                    );
            unavailableReason = unavailableReason == null
                    ? interventionReason
                    : unavailableReason + "\n" + interventionReason;
        }
        if (unavailableReason != null) {
            return createUnavailableServicePanel(
                    "Evidence",
                    unavailableReason
            );
        }
        return new EvidencePanel(
                services.evidenceService(),
                services.interventionService()
        );
    }

    private static String reasonOrFallback(String reason, String fallback) {
        return reason == null || reason.isBlank() ? fallback : reason;
    }

    private static JPanel createStartupPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        JLabel label = new JLabel(
                "Connecting to EcoSignal server...",
                SwingConstants.CENTER
        );
        panel.add(label, BorderLayout.CENTER);
        return panel;
    }

    private static JPanel createUnavailableServicePanel(
            String serviceName,
            String reason
    ) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        String messageText = serviceName + " service is unavailable.";
        if (reason != null && !reason.isBlank()) {
            messageText += "\n" + reason;
        }
        JTextArea message = new JTextArea(messageText);
        message.setEditable(false);
        message.setLineWrap(true);
        message.setWrapStyleWord(true);
        message.setOpaque(false);
        panel.add(message, BorderLayout.CENTER);
        return panel;
    }

    private static void showConnectionError(Exception exception) {
        exception.printStackTrace();
        JOptionPane.showMessageDialog(
                null,
                "Could not connect to EcoSignal server:\n" + exception,
                "Connection Error",
                JOptionPane.ERROR_MESSAGE
        );
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() ->
                new ObservationClientApp().setVisible(true)
        );
    }

    private record StartupServices(
            ObservationRemote observationService,
            IncidentRemote incidentService,
            String incidentUnavailableReason,
            InterventionRemote interventionService,
            String interventionUnavailableReason,
            EvidenceRemote evidenceService,
            String evidenceUnavailableReason
    ) {
    }
}
