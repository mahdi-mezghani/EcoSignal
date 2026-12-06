package ecosignal.desktop;

import ecosignal.domain.Observation;
import ecosignal.domain.ObservationCategory;
import ecosignal.rmi.ObservationRemote;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;

public class ObservationPanel extends JPanel {

    private final ObservationRemote observationService;

    private final JTextField userIdField = new JTextField("1");
    private final JTextField latitudeField = new JTextField();
    private final JTextField longitudeField = new JTextField();
    private final JComboBox<ObservationCategory> categoryBox =
            new JComboBox<>(ObservationCategory.values());
    private final JTextArea descriptionArea = new JTextArea(4, 25);
    private final JTextArea resultsArea = new JTextArea();
    private final JButton submitButton = new JButton("Submit Observation");
    private final JButton loadButton = new JButton("Load My Observations");
    private final JLabel statusLabel = new JLabel(" ");

    public ObservationPanel(ObservationRemote observationService) {
        this.observationService = Objects.requireNonNull(observationService);
        buildInterface();
    }

    private void buildInterface() {
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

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

        resultsArea.setEditable(false);
        resultsArea.setBorder(BorderFactory.createTitledBorder("Observations"));

        JPanel actions = new JPanel(new BorderLayout(8, 0));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttons.add(submitButton);
        buttons.add(loadButton);
        actions.add(buttons, BorderLayout.WEST);
        actions.add(statusLabel, BorderLayout.CENTER);

        add(form, BorderLayout.NORTH);
        add(new JScrollPane(resultsArea), BorderLayout.CENTER);
        add(actions, BorderLayout.SOUTH);

        submitButton.addActionListener(event -> submitObservation());
        loadButton.addActionListener(event -> loadObservations());
    }

    private void submitObservation() {
        final Long userId;
        final Observation observation;

        try {
            userId = Long.parseLong(userIdField.getText());
            observation = new Observation(
                    userId,
                    (ObservationCategory) categoryBox.getSelectedItem(),
                    Double.parseDouble(latitudeField.getText()),
                    Double.parseDouble(longitudeField.getText()),
                    descriptionArea.getText()
            );
        } catch (Exception exception) {
            statusLabel.setText("Observation submission input is invalid.");
            showError(exception);
            return;
        }

        setBusy(true, "Submitting observation...");
        new SwingWorker<SubmissionResult, Void>() {
            @Override
            protected SubmissionResult doInBackground() throws Exception {
                Observation saved =
                        observationService.submitObservation(observation);

                try {
                    List<Observation> observations =
                            observationService.getObservationsByUser(userId);
                    return new SubmissionResult(saved, observations, null);
                } catch (Exception refreshFailure) {
                    return new SubmissionResult(saved, null, refreshFailure);
                }
            }

            @Override
            protected void done() {
                try {
                    SubmissionResult result = get();
                    JOptionPane.showMessageDialog(
                            ObservationPanel.this,
                            "Observation submitted successfully. ID: "
                                    + result.savedObservation().getId()
                    );

                    if (result.refreshFailure() == null) {
                        displayObservations(result.observations());
                        statusLabel.setText("Observations refreshed.");
                    } else {
                        statusLabel.setText(
                                "Submitted, but refreshing observations failed."
                        );
                        showError(result.refreshFailure());
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    statusLabel.setText("Observation submission was interrupted.");
                    showError(exception);
                } catch (ExecutionException exception) {
                    statusLabel.setText("Observation submission failed.");
                    showWorkerError(exception);
                } finally {
                    setBusy(false, null);
                }
            }
        }.execute();
    }

    private void loadObservations() {
        final Long userId;
        try {
            userId = Long.parseLong(userIdField.getText());
        } catch (Exception exception) {
            statusLabel.setText("User ID is invalid.");
            showError(exception);
            return;
        }

        setBusy(true, "Loading observations...");
        new SwingWorker<List<Observation>, Void>() {
            @Override
            protected List<Observation> doInBackground() throws Exception {
                return observationService.getObservationsByUser(userId);
            }

            @Override
            protected void done() {
                try {
                    displayObservations(get());
                    statusLabel.setText("Observations loaded.");
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    statusLabel.setText("Loading observations was interrupted.");
                    showError(exception);
                } catch (ExecutionException exception) {
                    statusLabel.setText("Loading observations failed.");
                    showWorkerError(exception);
                } finally {
                    setBusy(false, null);
                }
            }
        }.execute();
    }

    private void displayObservations(List<Observation> observations) {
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
    }

    private void setBusy(boolean busy, String message) {
        submitButton.setEnabled(!busy);
        loadButton.setEnabled(!busy);
        if (busy) {
            statusLabel.setText(message);
        }
    }

    private void showWorkerError(ExecutionException exception) {
        Throwable cause = exception.getCause();
        if (cause instanceof Exception causeException) {
            showError(causeException);
        } else {
            showError(new Exception("Remote operation failed.", cause));
        }
    }

    private void showError(Exception exception) {
        exception.printStackTrace();

        JOptionPane.showMessageDialog(
                this,
                exception.getClass().getName() + "\n" + exception,
                "EcoSignal Error",
                JOptionPane.ERROR_MESSAGE
        );
    }

    private record SubmissionResult(
            Observation savedObservation,
            List<Observation> observations,
            Exception refreshFailure
    ) {
    }
}
