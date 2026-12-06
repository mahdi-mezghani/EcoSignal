package ecosignal.desktop;

import ecosignal.domain.Incident;
import ecosignal.domain.Observation;
import ecosignal.domain.ObservationCategory;
import ecosignal.rmi.IncidentRemote;
import ecosignal.rmi.ObservationRemote;

import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;

public class IncidentPanel extends JPanel {

    private final IncidentRemote incidentService;
    private final ObservationRemote observationService;

    private final DefaultListModel<Incident> incidentModel =
            new DefaultListModel<>();
    private final DefaultListModel<Observation> associatedObservationModel =
            new DefaultListModel<>();
    private final DefaultListModel<Observation> unassociatedObservationModel =
            new DefaultListModel<>();

    private final JList<Incident> incidentList = new JList<>(incidentModel);
    private final JList<Observation> associatedObservationList =
            new JList<>(associatedObservationModel);
    private final JList<Observation> unassociatedObservationList =
            new JList<>(unassociatedObservationModel);

    private final JComboBox<ObservationCategory> categorySelector =
            new JComboBox<>(ObservationCategory.values());
    private final JButton createButton = new JButton("Create Incident");
    private final JButton associateButton =
            new JButton("Associate Selected Observation");
    private final JButton refreshButton = new JButton("Refresh");

    private final JLabel incidentListStatus = new JLabel(" ");
    private final JLabel associatedStatus = new JLabel("Select an incident.");
    private final JLabel unassociatedListStatus = new JLabel(" ");
    private final JLabel associationHint = new JLabel(" ");
    private final JLabel statusLabel = new JLabel("Loading incidents...");
    private final JTextArea selectedObservationDetails = new JTextArea(3, 24);

    private boolean busy;
    private boolean dataStale = true;

    public IncidentPanel(
            IncidentRemote incidentService,
            ObservationRemote observationService
    ) {
        this.incidentService = Objects.requireNonNull(incidentService);
        this.observationService = Objects.requireNonNull(observationService);
        buildInterface();
        refreshData();
    }

    private void buildInterface() {
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        controls.add(refreshButton);
        controls.add(new JLabel("New incident category:"));
        controls.add(categorySelector);
        controls.add(createButton);

        incidentList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        incidentList.setCellRenderer(new IncidentRenderer());
        associatedObservationList.setCellRenderer(new ObservationRenderer());
        unassociatedObservationList.setSelectionMode(
                ListSelectionModel.SINGLE_SELECTION
        );
        unassociatedObservationList.setCellRenderer(new ObservationRenderer());

        selectedObservationDetails.setEditable(false);
        selectedObservationDetails.setLineWrap(true);
        selectedObservationDetails.setWrapStyleWord(true);

        JPanel incidentsPanel = new JPanel(new BorderLayout(6, 6));
        incidentsPanel.setBorder(new TitledBorder("Incidents"));
        incidentsPanel.add(incidentListStatus, BorderLayout.NORTH);
        incidentsPanel.add(new JScrollPane(incidentList), BorderLayout.CENTER);

        JPanel associatedPanel = new JPanel(new BorderLayout(6, 6));
        associatedPanel.setBorder(new TitledBorder("Selected Incident"));
        associatedPanel.add(associatedStatus, BorderLayout.NORTH);
        associatedPanel.add(
                new JScrollPane(associatedObservationList),
                BorderLayout.CENTER
        );

        JPanel unassociatedPanel = new JPanel(new BorderLayout(6, 6));
        unassociatedPanel.setBorder(
                new TitledBorder("Unassociated Observations")
        );
        unassociatedPanel.add(unassociatedListStatus, BorderLayout.NORTH);
        JPanel unassociatedContent = new JPanel(new BorderLayout(6, 6));
        unassociatedContent.add(
                new JScrollPane(unassociatedObservationList),
                BorderLayout.CENTER
        );
        JPanel selectedObservationPanel = new JPanel(new BorderLayout());
        selectedObservationPanel.setBorder(
                new TitledBorder("Selected Observation Details")
        );
        selectedObservationPanel.add(
                new JScrollPane(selectedObservationDetails),
                BorderLayout.CENTER
        );
        selectedObservationPanel.setPreferredSize(new Dimension(100, 105));
        unassociatedContent.add(selectedObservationPanel, BorderLayout.SOUTH);
        unassociatedPanel.add(unassociatedContent, BorderLayout.CENTER);

        JPanel associationControls = new JPanel(new BorderLayout(6, 4));
        associationControls.add(associationHint, BorderLayout.CENTER);
        associationControls.add(associateButton, BorderLayout.EAST);
        unassociatedPanel.add(associationControls, BorderLayout.SOUTH);

        JSplitPane rightSplit = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                associatedPanel,
                unassociatedPanel
        );
        rightSplit.setResizeWeight(0.45);

        JSplitPane content = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT,
                incidentsPanel,
                rightSplit
        );
        content.setResizeWeight(0.4);

        add(controls, BorderLayout.NORTH);
        add(content, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        refreshButton.addActionListener(event -> refreshData());
        createButton.addActionListener(event -> createIncident());
        associateButton.addActionListener(event -> associateObservation());
        incidentList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                displaySelectedIncident();
                updateActionState();
            }
        });
        unassociatedObservationList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                displaySelectedObservation();
                updateActionState();
            }
        });
    }

    private void refreshData() {
        if (busy) {
            return;
        }

        Long selectedIncidentId = selectedIncidentId();
        setBusy(true, "Refreshing incidents and observations...");
        new SwingWorker<IncidentData, Void>() {
            @Override
            protected IncidentData doInBackground() throws Exception {
                return loadData();
            }

            @Override
            protected void done() {
                try {
                    applyData(get(), selectedIncidentId);
                    statusLabel.setText("Incident data refreshed.");
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    markDataStale();
                    statusLabel.setText("Refreshing incident data was interrupted.");
                    showError("Refresh failed", exception);
                } catch (ExecutionException exception) {
                    markDataStale();
                    statusLabel.setText("Refreshing incident data failed.");
                    showWorkerError("Refresh failed", exception);
                } finally {
                    setBusy(false, null);
                }
            }
        }.execute();
    }

    private void createIncident() {
        if (busy) {
            return;
        }

        ObservationCategory category =
                (ObservationCategory) categorySelector.getSelectedItem();
        if (category == null) {
            statusLabel.setText("Select an incident category.");
            showError(
                    "Invalid incident",
                    new IllegalArgumentException(
                            "An incident category must be selected."
                    )
            );
            return;
        }

        runMutation(
                "Incident creation",
                "Creating incident...",
                () -> {
                    Incident created =
                            incidentService.createIncident(new Incident(category));
                    return created == null ? null : created.getId();
                }
        );
    }

    private void associateObservation() {
        if (busy) {
            return;
        }

        Incident incident = incidentList.getSelectedValue();
        Observation observation =
                unassociatedObservationList.getSelectedValue();
        if (incident == null || observation == null
                || incident.getId() == null || observation.getId() == null) {
            statusLabel.setText(
                    "Select an incident and an unassociated observation."
            );
            showError(
                    "Selection required",
                    new IllegalArgumentException(
                            "Select an incident and an unassociated observation."
                    )
            );
            return;
        }

        if (incident.getCategory() != observation.getCategory()) {
            statusLabel.setText(
                    "The incident and observation categories must match."
            );
            showError(
                    "Categories do not match",
                    new IllegalArgumentException(
                            "The incident and observation categories must match."
                    )
            );
            return;
        }

        Long incidentId = incident.getId();
        Long observationId = observation.getId();
        runMutation(
                "Observation association",
                "Associating observation...",
                () -> {
                    incidentService.associateObservation(
                            incidentId,
                            observationId
                    );
                    return incidentId;
                }
        );
    }

    private void runMutation(
            String actionName,
            String pendingMessage,
            Mutation mutation
    ) {
        Long currentlySelectedIncidentId = selectedIncidentId();
        setBusy(true, pendingMessage);
        new SwingWorker<MutationResult, Void>() {
            @Override
            protected MutationResult doInBackground() throws Exception {
                Long incidentId = mutation.execute();
                try {
                    return new MutationResult(
                            incidentId,
                            loadData(),
                            null
                    );
                } catch (Exception refreshFailure) {
                    return new MutationResult(
                            incidentId,
                            null,
                            refreshFailure
                    );
                }
            }

            @Override
            protected void done() {
                try {
                    MutationResult result = get();
                    if (result.refreshFailure() == null) {
                        Long incidentToSelect = result.incidentId() == null
                                ? currentlySelectedIncidentId
                                : result.incidentId();
                        applyData(result.data(), incidentToSelect);
                        statusLabel.setText(
                                result.incidentId() == null
                                        ? actionName + " succeeded."
                                        : actionName + " succeeded for incident #"
                                                + result.incidentId() + "."
                        );
                    } else {
                        markDataStale();
                        statusLabel.setText(
                                actionName
                                        + " succeeded, but refreshing the lists failed."
                        );
                        showError(
                                "Refresh failed after " + actionName,
                                result.refreshFailure()
                        );
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    markDataStale();
                    statusLabel.setText(actionName + " was interrupted.");
                    showError(actionName + " failed", exception);
                } catch (ExecutionException exception) {
                    markDataStale();
                    statusLabel.setText(actionName + " failed.");
                    showWorkerError(actionName + " failed", exception);
                } finally {
                    setBusy(false, null);
                }
            }
        }.execute();
    }

    private IncidentData loadData() throws Exception {
        List<Incident> incidents = null;
        List<Observation> unassociatedObservations = null;
        Exception readFailure = null;
        try {
            incidents = incidentService.getAllIncidentsWithObservations();
        } catch (Exception exception) {
            readFailure = exception;
        }
        try {
            unassociatedObservations =
                    observationService.getUnassociatedObservations();
        } catch (Exception exception) {
            if (readFailure == null) {
                readFailure = exception;
            } else {
                readFailure.addSuppressed(exception);
            }
        }
        if (readFailure != null) {
            throw readFailure;
        }
        return new IncidentData(incidents, unassociatedObservations);
    }

    private void applyData(IncidentData data, Long selectedIncidentId) {
        dataStale = false;
        incidentList.clearSelection();
        unassociatedObservationList.clearSelection();

        incidentModel.clear();
        for (Incident incident : data.incidents()) {
            incidentModel.addElement(incident);
        }

        unassociatedObservationModel.clear();
        for (Observation observation : data.unassociatedObservations()) {
            unassociatedObservationModel.addElement(observation);
        }

        incidentListStatus.setText(incidentModel.isEmpty()
                ? "No incidents found."
                : incidentModel.size() + " incident(s) found.");
        unassociatedListStatus.setText(unassociatedObservationModel.isEmpty()
                ? "No unassociated observations found."
                : unassociatedObservationModel.size()
                        + " unassociated observation(s) found.");

        if (selectedIncidentId != null) {
            for (int index = 0; index < incidentModel.size(); index++) {
                if (selectedIncidentId.equals(
                        incidentModel.get(index).getId()
                )) {
                    incidentList.setSelectedIndex(index);
                    break;
                }
            }
        }

        displaySelectedIncident();
        displaySelectedObservation();
        updateActionState();
    }

    private void displaySelectedIncident() {
        Incident incident = incidentList.getSelectedValue();
        associatedObservationModel.clear();
        if (incident == null) {
            associatedStatus.setText("Select an incident.");
            return;
        }

        for (Observation observation : incident.getObservations()) {
            associatedObservationModel.addElement(observation);
        }

        int observationCount = incident.getObservations().size();
        associatedStatus.setText(
                "Incident #" + incident.getId()
                        + " | " + incident.getCategory()
                        + " | " + incident.getStatus()
                        + " | " + incident.getCreatedAt()
                        + (observationCount == 0
                                ? " | No observations associated."
                                : " | " + observationCount
                                        + " associated observation(s).")
        );
    }

    private Long selectedIncidentId() {
        Incident incident = incidentList.getSelectedValue();
        return incident == null ? null : incident.getId();
    }

    private void setBusy(boolean busy, String message) {
        this.busy = busy;
        if (message != null) {
            statusLabel.setText(message);
        }
        updateActionState();
    }

    private void markDataStale() {
        dataStale = true;
        unassociatedObservationList.clearSelection();
        displaySelectedObservation();
        updateActionState();
    }

    private void displaySelectedObservation() {
        Observation observation =
                unassociatedObservationList.getSelectedValue();
        if (observation == null) {
            selectedObservationDetails.setText("");
            return;
        }

        selectedObservationDetails.setText(
                "Observation #" + observation.getId()
                        + "\nCategory: " + observation.getCategory()
                        + "\nDescription: " + observation.getDescription()
        );
        selectedObservationDetails.setCaretPosition(0);
    }

    private void updateActionState() {
        refreshButton.setEnabled(!busy);
        createButton.setEnabled(!busy && !dataStale);
        categorySelector.setEnabled(!busy && !dataStale);
        incidentList.setEnabled(!busy);
        unassociatedObservationList.setEnabled(!busy);

        Incident incident = incidentList.getSelectedValue();
        Observation observation =
                unassociatedObservationList.getSelectedValue();
        boolean selectionsMatch = incident != null
                && observation != null
                && incident.getId() != null
                && observation.getId() != null
                && incident.getCategory() == observation.getCategory();
        associateButton.setEnabled(!busy && !dataStale && selectionsMatch);

        if (dataStale) {
            associationHint.setText("Refresh data before making changes.");
        } else if (incident == null) {
            associationHint.setText("Select an incident.");
        } else if (observation == null) {
            associationHint.setText(
                    "Select an unassociated observation."
            );
        } else if (incident.getCategory() != observation.getCategory()) {
            associationHint.setText("Categories must match.");
        } else {
            associationHint.setText("Ready to associate.");
        }
    }

    private void showWorkerError(
            String title,
            ExecutionException exception
    ) {
        Throwable cause = exception.getCause() == null
                ? exception
                : exception.getCause();
        showError(title, cause);
    }

    private void showError(String title, Throwable exception) {
        exception.printStackTrace();
        String message = exception.toString();
        if (exception.getCause() != null) {
            message += "\nCaused by: " + exception.getCause();
        }
        Object dialogMessage = message;
        if (message.length() > 160 || message.contains("\n")) {
            JTextArea details = new JTextArea(message, 7, 48);
            details.setEditable(false);
            details.setLineWrap(true);
            details.setWrapStyleWord(true);
            details.setCaretPosition(0);
            JScrollPane scrollPane = new JScrollPane(details);
            scrollPane.setPreferredSize(new Dimension(520, 180));
            dialogMessage = scrollPane;
        }
        JOptionPane.showMessageDialog(
                this,
                dialogMessage,
                title,
                JOptionPane.ERROR_MESSAGE
        );
    }

    private record IncidentData(
            List<Incident> incidents,
            List<Observation> unassociatedObservations
    ) {
    }

    private record MutationResult(
            Long incidentId,
            IncidentData data,
            Exception refreshFailure
    ) {
    }

    @FunctionalInterface
    private interface Mutation {
        Long execute() throws Exception;
    }

    private static final class IncidentRenderer
            extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(
                JList<?> list,
                Object value,
                int index,
                boolean selected,
                boolean cellHasFocus
        ) {
            JLabel label = (JLabel) super.getListCellRendererComponent(
                    list,
                    value,
                    index,
                    selected,
                    cellHasFocus
            );
            if (value instanceof Incident incident) {
                int count = incident.getObservations().size();
                label.setText(
                        "Incident #" + incident.getId()
                                + " | " + incident.getCategory()
                                + " | " + incident.getStatus()
                                + (count == 0
                                        ? " | No observations"
                                        : " | " + count + " observation(s)")
                );
            }
            return label;
        }
    }

    private static final class ObservationRenderer
            extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(
                JList<?> list,
                Object value,
                int index,
                boolean selected,
                boolean cellHasFocus
        ) {
            JLabel label = (JLabel) super.getListCellRendererComponent(
                    list,
                    value,
                    index,
                    selected,
                    cellHasFocus
            );
            if (value instanceof Observation observation) {
                label.setText(
                        "Observation #" + observation.getId()
                                + " | " + observation.getCategory()
                                    + " | " + previewDescription(
                                            observation.getDescription()
                                    )
                );
            }
            return label;
        }

        private static String previewDescription(String description) {
            String preview = description.replaceAll("\\s+", " ").trim();
            if (preview.length() <= 60) {
                return preview;
            }
            return preview.substring(0, 57) + "...";
        }
    }
}
