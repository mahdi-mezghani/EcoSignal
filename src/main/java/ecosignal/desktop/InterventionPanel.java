package ecosignal.desktop;

import ecosignal.domain.Incident;
import ecosignal.domain.Intervention;
import ecosignal.domain.InterventionStatus;
import ecosignal.rmi.IncidentRemote;
import ecosignal.rmi.InterventionRemote;

import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutionException;

public class InterventionPanel extends JPanel {

    private final InterventionRemote interventionService;
    private final IncidentRemote incidentService;
    private final String incidentUnavailableReason;

    private final DefaultListModel<Intervention> interventionModel =
            new DefaultListModel<>();
    private final JList<Intervention> interventionList =
            new JList<>(interventionModel);
    private final DefaultComboBoxModel<Incident> incidentModel =
            new DefaultComboBoxModel<>();
    private final JComboBox<Incident> incidentSelector =
            new JComboBox<>(incidentModel);

    private final JTextArea detailsArea = new JTextArea(8, 32);
    private final JTextArea descriptionArea = new JTextArea(2, 18);
    private final JTextField organizationIdField = new JTextField();
    private final JTextField agentIdField = new JTextField();
    private final JComboBox<InterventionStatus> statusSelector =
            new JComboBox<>();

    private final JButton refreshButton = new JButton("Refresh");
    private final JButton createButton = new JButton("Create Intervention");
    private final JButton assignButton = new JButton("Assign Agent");
    private final JButton updateStatusButton = new JButton("Update Status");

    private final JLabel interventionListStatus = new JLabel(" ");
    private final JLabel creationAvailabilityStatus = new JLabel(" ");
    private final JLabel statusLabel = new JLabel("Loading interventions...");

    private Map<Long, Incident> incidentsById = new HashMap<>();
    private boolean busy;
    private boolean dataStale = true;
    private boolean incidentDataComplete;

    public InterventionPanel(
            InterventionRemote interventionService,
            IncidentRemote incidentService,
            String incidentUnavailableReason
    ) {
        this.interventionService = Objects.requireNonNull(interventionService);
        this.incidentService = incidentService;
        this.incidentUnavailableReason = incidentUnavailableReason;

        buildInterface();
        refreshData();
    }

    private void buildInterface() {
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel controls = new JPanel(new BorderLayout(8, 0));
        controls.add(refreshButton, BorderLayout.WEST);
        controls.add(statusLabel, BorderLayout.CENTER);

        interventionList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        interventionList.setCellRenderer(new InterventionRenderer());

        detailsArea.setEditable(false);
        detailsArea.setLineWrap(true);
        detailsArea.setWrapStyleWord(true);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);

        JPanel interventionPanel = new JPanel(new BorderLayout(6, 6));
        interventionPanel.setBorder(new TitledBorder("Interventions"));
        interventionPanel.add(interventionListStatus, BorderLayout.NORTH);
        interventionPanel.add(
                new JScrollPane(interventionList),
                BorderLayout.CENTER
        );

        JPanel detailsPanel = new JPanel(new BorderLayout());
        detailsPanel.setBorder(new TitledBorder("Selected Intervention"));
        detailsPanel.add(new JScrollPane(detailsArea), BorderLayout.CENTER);

        JSplitPane dataSplit = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT,
                interventionPanel,
                detailsPanel
        );
        dataSplit.setResizeWeight(0.45);

        JPanel forms = new JPanel(new GridLayout(1, 3, 8, 0));
        forms.add(createCreationForm());
        forms.add(createAssignmentForm());
        forms.add(createStatusForm());

        add(controls, BorderLayout.NORTH);
        add(dataSplit, BorderLayout.CENTER);
        add(forms, BorderLayout.SOUTH);

        refreshButton.addActionListener(event -> refreshData());
        createButton.addActionListener(event -> createIntervention());
        assignButton.addActionListener(event -> assignAgent());
        updateStatusButton.addActionListener(event -> updateStatus());
        interventionList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                agentIdField.setText("");
                displaySelectedIntervention();
                updateActionState();
            }
        });
        incidentSelector.addActionListener(event -> updateActionState());
        statusSelector.addActionListener(event -> updateActionState());
    }

    private JPanel createCreationForm() {
        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.setBorder(new TitledBorder("Create Intervention"));

        JPanel fields = new JPanel(new GridLayout(0, 2, 6, 6));
        fields.add(new JLabel("Incident:"));
        incidentSelector.setRenderer(new IncidentRenderer());
        fields.add(incidentSelector);
        fields.add(new JLabel("Organization ID:"));
        fields.add(organizationIdField);
        fields.add(new JLabel("Description:"));
        fields.add(new JScrollPane(descriptionArea));
        fields.add(new JLabel());
        fields.add(createButton);

        panel.add(fields, BorderLayout.CENTER);
        panel.add(creationAvailabilityStatus, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel createAssignmentForm() {
        JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
        panel.setBorder(new TitledBorder("Assign Field Agent"));
        panel.add(new JLabel("Agent ID:"));
        panel.add(agentIdField);
        panel.add(new JLabel());
        panel.add(assignButton);
        return panel;
    }

    private JPanel createStatusForm() {
        JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
        panel.setBorder(new TitledBorder("Update Status"));
        panel.add(new JLabel("Next status:"));
        panel.add(statusSelector);
        panel.add(new JLabel());
        panel.add(updateStatusButton);
        return panel;
    }

    private void refreshData() {
        if (busy) {
            return;
        }

        Long selectedInterventionId = selectedInterventionId();
        Long selectedIncidentId = selectedCreationIncidentId();
        setBusy(
                true,
                incidentService == null
                        ? "Refreshing interventions..."
                        : "Refreshing interventions and incidents..."
        );

        new SwingWorker<PanelData, Void>() {
            @Override
            protected PanelData doInBackground() throws Exception {
                return loadData();
            }

            @Override
            protected void done() {
                try {
                    PanelData data = get();
                    if (data.interventions() == null) {
                        markDataStale();
                        statusLabel.setText(
                                "Intervention retrieval failed; displaying the previous data as stale."
                        );
                        showError(
                                "Intervention refresh failed",
                                data.interventionFailure()
                        );
                    } else {
                        applyData(
                                data,
                                selectedInterventionId,
                                selectedIncidentId
                        );
                        if (incidentService == null) {
                            statusLabel.setText(
                                    "Interventions refreshed; incident details are unavailable."
                            );
                        } else if (data.incidentFailure() != null) {
                            statusLabel.setText(
                                    "Interventions loaded, but incident details could not be refreshed. "
                                            + "The snapshot is incomplete; mutations are disabled."
                            );
                            showError(
                                    "Incident details refresh failed",
                                    data.incidentFailure()
                            );
                        } else {
                            statusLabel.setText(
                                    "Interventions and incidents refreshed."
                            );
                        }
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    markDataStale();
                    statusLabel.setText("Refreshing intervention data was interrupted.");
                    showError("Refresh failed", exception);
                } catch (ExecutionException exception) {
                    markDataStale();
                    statusLabel.setText("Refreshing intervention data failed.");
                    showWorkerError("Refresh failed", exception);
                } finally {
                    setBusy(false, null);
                }
            }
        }.execute();
    }

    private PanelData loadData() {
        List<Intervention> interventions = null;
        List<Incident> incidents = null;
        Exception interventionFailure = null;
        Exception incidentFailure = null;

        try {
            interventions = Objects.requireNonNull(
                    interventionService.getAllInterventions(),
                    "Intervention service returned no list."
            );
        } catch (Exception exception) {
            interventionFailure = exception;
        }

        if (incidentService != null) {
            try {
                incidents = Objects.requireNonNull(
                        incidentService.getAllIncidentsWithObservations(),
                        "Incident service returned no list."
                );
            } catch (Exception exception) {
                incidentFailure = exception;
            }
        }

        return new PanelData(
                interventions,
                incidents,
                interventionFailure,
                incidentFailure
        );
    }

    private void createIntervention() {
        if (busy || dataStale || incidentService == null) {
            return;
        }

        Incident incident = (Incident) incidentSelector.getSelectedItem();
        if (incident == null || incident.getId() == null) {
            showValidationError(
                    "Select an incident before creating an intervention."
            );
            return;
        }

        final Long organizationId;
        final String description = descriptionArea.getText().trim();
        try {
            organizationId = parsePositiveId(
                    organizationIdField,
                    "Organization ID"
            );
            if (description.isEmpty()) {
                throw new IllegalArgumentException(
                        "Description must not be blank."
                );
            }
        } catch (IllegalArgumentException exception) {
            showValidationError(exception.getMessage());
            return;
        }

        Long incidentId = incident.getId();
        runMutation(
                "Intervention creation",
                "Creating intervention...",
                () -> {
                    Intervention created =
                            interventionService.createIntervention(
                                    new Intervention(
                                            incidentId,
                                            organizationId,
                                            null,
                                            description
                                    )
                            );
                    return created == null ? null : created.getId();
                }
        );
    }

    private void assignAgent() {
        if (busy || dataStale) {
            return;
        }

        Intervention intervention = interventionList.getSelectedValue();
        if (intervention == null || intervention.getId() == null) {
            showValidationError("Select an intervention to assign.");
            return;
        }
        if (!intervention.getStatus().canTransitionTo(
                InterventionStatus.ASSIGNED
        )) {
            showValidationError(
                    "The selected intervention is not currently assignable."
            );
            return;
        }

        final Long agentId;
        try {
            agentId = parsePositiveId(agentIdField, "Agent ID");
        } catch (IllegalArgumentException exception) {
            showValidationError(exception.getMessage());
            return;
        }

        Long interventionId = intervention.getId();
        runMutation(
                "Agent assignment",
                "Assigning field agent...",
                () -> {
                    interventionService.assignAgent(interventionId, agentId);
                    return interventionId;
                }
        );
    }

    private void updateStatus() {
        if (busy || dataStale) {
            return;
        }

        Intervention intervention = interventionList.getSelectedValue();
        InterventionStatus nextStatus =
                (InterventionStatus) statusSelector.getSelectedItem();
        if (intervention == null || intervention.getId() == null) {
            showValidationError("Select an intervention to update.");
            return;
        }
        if (nextStatus == null
                || nextStatus == InterventionStatus.ASSIGNED
                || !intervention.getStatus().canTransitionTo(nextStatus)) {
            showValidationError("Select a valid next status.");
            return;
        }

        Long interventionId = intervention.getId();
        runMutation(
                "Status update",
                "Updating intervention status...",
                () -> {
                    interventionService.updateStatus(
                            interventionId,
                            nextStatus
                    );
                    return interventionId;
                }
        );
    }

    private void runMutation(
            String actionName,
            String pendingMessage,
            Mutation mutation
    ) {
        Long selectedInterventionId = selectedInterventionId();
        Long selectedIncidentId = selectedCreationIncidentId();
        setBusy(true, pendingMessage);

        new SwingWorker<MutationResult, Void>() {
            @Override
            protected MutationResult doInBackground() throws Exception {
                Long changedInterventionId = mutation.execute();
                return new MutationResult(changedInterventionId, loadData());
            }

            @Override
            protected void done() {
                try {
                    MutationResult result = get();
                    PanelData data = result.data();
                    if (data.interventions() == null) {
                        markDataStale();
                        statusLabel.setText(
                                actionName
                                        + " succeeded, but refreshing interventions failed. "
                                        + "The previous data is stale."
                        );
                        showError(
                                "Intervention refresh failed after " + actionName,
                                data.interventionFailure()
                        );
                    } else {
                        Long interventionToSelect =
                                result.interventionId() == null
                                        ? selectedInterventionId
                                        : result.interventionId();
                        applyData(
                                data,
                                interventionToSelect,
                                selectedIncidentId
                        );
                        if (incidentService == null) {
                            statusLabel.setText(
                                    actionName
                                            + " succeeded; interventions refreshed, "
                                            + "but incident details are unavailable."
                            );
                        } else if (data.incidentFailure() != null) {
                            statusLabel.setText(
                                    actionName
                                            + " succeeded; interventions refreshed, "
                                            + "but incident details could not be refreshed. "
                                            + "Mutations are disabled until a complete refresh."
                            );
                            showError(
                                    "Incident refresh failed after " + actionName,
                                    data.incidentFailure()
                            );
                        } else {
                            statusLabel.setText(actionName + " succeeded.");
                        }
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

    private void applyData(
            PanelData data,
            Long selectedInterventionId,
            Long selectedIncidentId
    ) {
        incidentDataComplete = incidentService != null
                && data.interventions() != null
                && data.incidents() != null
                && data.interventionFailure() == null
                && data.incidentFailure() == null;
        dataStale = data.interventionFailure() != null
                || (incidentService != null && data.incidentFailure() != null);

        incidentsById = new HashMap<>();
        incidentModel.removeAllElements();
        if (data.incidents() != null) {
            for (Incident incident : data.incidents()) {
                incidentModel.addElement(incident);
                if (incident.getId() != null) {
                    incidentsById.put(incident.getId(), incident);
                }
            }
        }

        interventionList.clearSelection();
        interventionModel.clear();
        for (Intervention intervention : data.interventions()) {
            interventionModel.addElement(intervention);
        }

        interventionListStatus.setText(interventionModel.isEmpty()
                ? "No interventions found."
                : interventionModel.size() + " intervention(s) found.");

        if (incidentService == null) {
            creationAvailabilityStatus.setText(
                    incidentUnavailableReason == null
                            || incidentUnavailableReason.isBlank()
                            ? "Incident service unavailable; creation is disabled."
                            : "Incident service unavailable; creation is disabled. "
                                    + incidentUnavailableReason
            );
            creationAvailabilityStatus.setToolTipText(
                    incidentUnavailableReason
            );
        } else if (data.incidentFailure() != null) {
            creationAvailabilityStatus.setText(
                    "Incident details could not be refreshed; creation is disabled."
            );
            creationAvailabilityStatus.setToolTipText(
                    data.incidentFailure().toString()
            );
        } else if (incidentModel.getSize() == 0) {
            creationAvailabilityStatus.setText(
                    "No incidents found; create one in the Incidents tab first."
            );
            creationAvailabilityStatus.setToolTipText(null);
        } else {
            creationAvailabilityStatus.setText(" ");
            creationAvailabilityStatus.setToolTipText(null);
        }

        if (selectedIncidentId != null) {
            selectIncident(selectedIncidentId);
        }
        if (selectedInterventionId != null) {
            selectIntervention(selectedInterventionId);
        }

        displaySelectedIntervention();
        updateActionState();
    }

    private void selectIncident(Long incidentId) {
        for (int index = 0; index < incidentModel.getSize(); index++) {
            Incident incident = incidentModel.getElementAt(index);
            if (incidentId.equals(incident.getId())) {
                incidentSelector.setSelectedIndex(index);
                return;
            }
        }
        incidentSelector.setSelectedItem(null);
    }

    private void selectIntervention(Long interventionId) {
        for (int index = 0; index < interventionModel.size(); index++) {
            Intervention intervention = interventionModel.get(index);
            if (interventionId.equals(intervention.getId())) {
                interventionList.setSelectedIndex(index);
                return;
            }
        }
    }

    private void displaySelectedIntervention() {
        Intervention intervention = interventionList.getSelectedValue();
        statusSelector.removeAllItems();
        if (intervention == null) {
            detailsArea.setText("Select an intervention to view its details.");
            updateActionState();
            return;
        }

        Incident incident = incidentsById.get(intervention.getIncidentId());
        String incidentDetails = incident == null
                ? "Incident #" + intervention.getIncidentId()
                        + " (not present in the current incident data)"
                : "Incident #" + incident.getId()
                        + " | Category: " + incident.getCategory()
                        + " | Status: " + incident.getStatus();

        detailsArea.setText(
                "Intervention #" + intervention.getId()
                        + "\n" + incidentDetails
                        + "\nOrganization ID: " + intervention.getOrganizationId()
                        + "\nAssigned agent ID: "
                        + (intervention.getAssignedAgentId() == null
                                ? "Not assigned"
                                : intervention.getAssignedAgentId())
                        + "\nStatus: " + intervention.getStatus()
                        + "\nCreated: " + intervention.getCreatedAt()
                        + "\nStarted: " + intervention.getStartedAt()
                        + "\nCompleted: " + intervention.getCompletedAt()
                        + "\nDescription: " + intervention.getDescription()
        );
        detailsArea.setCaretPosition(0);

        for (InterventionStatus candidate : InterventionStatus.values()) {
            if (candidate != InterventionStatus.ASSIGNED
                    && intervention.getStatus().canTransitionTo(candidate)) {
                statusSelector.addItem(candidate);
            }
        }
        statusSelector.setSelectedItem(null);
        updateActionState();
    }

    private void updateActionState() {
        boolean canMutate = !busy && !dataStale;
        refreshButton.setEnabled(!busy);
        interventionList.setEnabled(!busy);

        boolean creationAvailable =
                canMutate && incidentDataComplete
                        && incidentSelector.getSelectedItem() instanceof Incident;
        incidentSelector.setEnabled(
                canMutate && incidentDataComplete
        );
        organizationIdField.setEnabled(
                canMutate && incidentDataComplete
        );
        descriptionArea.setEnabled(
                canMutate && incidentDataComplete
        );
        createButton.setEnabled(creationAvailable);

        Intervention intervention = interventionList.getSelectedValue();
        boolean assignmentAvailable = canMutate
                && intervention != null
                && intervention.getStatus().canTransitionTo(
                        InterventionStatus.ASSIGNED
                );
        agentIdField.setEnabled(assignmentAvailable);
        assignButton.setEnabled(assignmentAvailable);

        InterventionStatus selectedStatus =
                (InterventionStatus) statusSelector.getSelectedItem();
        boolean statusSelectorAvailable = canMutate
                && intervention != null
                && statusSelector.getItemCount() > 0;
        boolean validStatusSelected = statusSelectorAvailable
                && selectedStatus != null
                && selectedStatus != InterventionStatus.ASSIGNED
                && intervention.getStatus().canTransitionTo(selectedStatus);
        statusSelector.setEnabled(statusSelectorAvailable);
        updateStatusButton.setEnabled(validStatusSelected);
    }

    private Long selectedInterventionId() {
        Intervention intervention = interventionList.getSelectedValue();
        return intervention == null ? null : intervention.getId();
    }

    private Long selectedCreationIncidentId() {
        Incident incident = (Incident) incidentSelector.getSelectedItem();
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
        incidentDataComplete = false;
        updateActionState();
    }

    private Long parsePositiveId(JTextField field, String label) {
        try {
            long id = Long.parseLong(field.getText().trim());
            if (id <= 0) {
                throw new NumberFormatException();
            }
            return id;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    label + " must be a positive whole number."
            );
        }
    }

    private void showValidationError(String message) {
        statusLabel.setText(message);
        showError(
                "Check the entered information",
                new IllegalArgumentException(message)
        );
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
        StringBuilder message = new StringBuilder();
        Throwable cause = exception;
        int depth = 0;
        while (cause != null && depth < 8) {
            if (depth > 0) {
                message.append("\nCaused by: ");
            }
            message.append(cause);
            cause = cause.getCause();
            depth++;
        }

        Object dialogMessage = message.toString();
        if (message.length() > 160 || message.indexOf("\n") >= 0) {
            JTextArea details = new JTextArea(message.toString(), 7, 48);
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

    private class InterventionRenderer extends DefaultListCellRenderer {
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
            if (value instanceof Intervention intervention) {
                Incident incident =
                        incidentsById.get(intervention.getIncidentId());
                String incidentSummary = incident == null
                        ? "Incident #" + intervention.getIncidentId()
                        : "Incident #" + incident.getId()
                                + " | " + incident.getCategory()
                                + " | " + incident.getStatus();
                label.setText(
                        "Intervention #" + intervention.getId()
                                + " | " + intervention.getStatus()
                                + " | " + incidentSummary
                );
            }
            return label;
        }
    }

    private static class IncidentRenderer extends DefaultListCellRenderer {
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
                label.setText(
                        "Incident #" + incident.getId()
                                + " | " + incident.getCategory()
                                + " | " + incident.getStatus()
                );
            }
            return label;
        }
    }

    private record PanelData(
            List<Intervention> interventions,
            List<Incident> incidents,
            Exception interventionFailure,
            Exception incidentFailure
    ) {
    }

    private record MutationResult(
            Long interventionId,
            PanelData data
    ) {
    }

    @FunctionalInterface
    private interface Mutation {
        Long execute() throws Exception;
    }
}
