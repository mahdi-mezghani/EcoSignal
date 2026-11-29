
package ecosignal.desktop;

import ecosignal.domain.Observation;
import ecosignal.domain.ObservationCategory;
import ecosignal.rmi.ObservationRemote;
import ecosignal.rmi.JndiUtil;

import javax.naming.Context;
import javax.swing.*;
import java.awt.*;
import java.util.List;

public class ObservationClientApp extends JFrame {

    private final ObservationRemote observationService;

    private final JTextField userIdField = new JTextField("1");
    private final JTextField latitudeField = new JTextField();
    private final JTextField longitudeField = new JTextField();

    private final JComboBox<ObservationCategory> categoryBox =
            new JComboBox<>(ObservationCategory.values());

    private final JTextArea descriptionArea = new JTextArea(4, 25);
    private final JTextArea resultsArea = new JTextArea();

    public ObservationClientApp() throws Exception {

        Context context = JndiUtil.createContext("localhost", 1099);

        observationService = (ObservationRemote)
                context.lookup("ObservationService");

        setTitle("EcoSignal - Observation Client");
        setSize(650, 550);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        buildInterface();
    }

    private void buildInterface() {

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        form.setBorder(BorderFactory.createTitledBorder(
                "Submit Environmental Observation"));

        form.add(new JLabel("User ID:"));
        form.add(userIdField);

        form.add(new JLabel("Category:"));
        form.add(categoryBox);

        form.add(new JLabel("Latitude:"));
        form.add(latitudeField);

        form.add(new JLabel("Longitude:"));
        form.add(longitudeField);

        form.add(new JLabel("Description:"));
        form.add(new JScrollPane(descriptionArea));

        JButton submitButton = new JButton("Submit Observation");
        JButton loadButton = new JButton("Load My Observations");

        JPanel buttons = new JPanel();
        buttons.add(submitButton);
        buttons.add(loadButton);

        resultsArea.setEditable(false);
        resultsArea.setBorder(BorderFactory.createTitledBorder(
                "Observations"));

        add(form, BorderLayout.NORTH);
        add(buttons, BorderLayout.CENTER);
        add(new JScrollPane(resultsArea), BorderLayout.SOUTH);

        submitButton.addActionListener(e -> submitObservation());
        loadButton.addActionListener(e -> loadObservations());
    }

    private void submitObservation() {

        try {
            Long userId = Long.parseLong(userIdField.getText());

            Observation observation = new Observation(
                    userId,
                    (ObservationCategory) categoryBox.getSelectedItem(),
                    Double.parseDouble(latitudeField.getText()),
                    Double.parseDouble(longitudeField.getText()),
                    descriptionArea.getText()
            );

            Observation saved =
                    observationService.submitObservation(observation);

            JOptionPane.showMessageDialog(
                    this,
                    "Observation submitted successfully. ID: "
                            + saved.getId()
            );

            loadObservations();

        } catch (Exception ex) {
            showError(ex);
        }
    }

    private void loadObservations() {

        try {
            Long userId = Long.parseLong(userIdField.getText());

            List<Observation> observations =
                    observationService.getObservationsByUser(userId);

            resultsArea.setText("");

            for (Observation observation : observations) {
                resultsArea.append(
                        "ID: " + observation.getId() + "\n" +
                                "Category: " + observation.getCategory() + "\n" +
                                "Description: " + observation.getDescription() +
                                "\n-----------------------------\n"
                );
            }

            if (observations.isEmpty()) {
                resultsArea.setText("No observations found.");
            }

        } catch (Exception ex) {
            showError(ex);
        }
    }

    private void showError(Exception ex) {

        ex.printStackTrace();

        JOptionPane.showMessageDialog(
                this,
                ex.getClass().getName() + "\n" + ex,
                "EcoSignal Error",
                JOptionPane.ERROR_MESSAGE
        );
    }

    public static void main(String[] args) {

        SwingUtilities.invokeLater(() -> {
            try {
                new ObservationClientApp().setVisible(true);
            } catch (Exception ex) {

                ex.printStackTrace();

                JOptionPane.showMessageDialog(
                        null,
                        "Could not connect to EcoSignal server:\n"
                                + ex,
                        "Connection Error",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        });
    }
}
