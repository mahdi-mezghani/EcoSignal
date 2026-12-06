package ecosignal.desktop;

import ecosignal.domain.Evidence;
import ecosignal.domain.EvidenceStatus;
import ecosignal.domain.Intervention;
import ecosignal.rmi.EvidenceRemote;
import ecosignal.rmi.InterventionRemote;

import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.rmi.RemoteException;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;

public class EvidencePanel extends JPanel {

    private final EvidenceRemote evidenceService;
    private final InterventionRemote interventionService;

    private final DefaultComboBoxModel<Intervention> interventionModel =
            new DefaultComboBoxModel<>();
    private final JComboBox<Intervention> interventionSelector =
            new JComboBox<>(interventionModel);
    private final DefaultListModel<Evidence> evidenceModel =
            new DefaultListModel<>();
    private final JList<Evidence> evidenceList = new JList<>(evidenceModel);

    private final JTextArea detailsArea = new JTextArea(8, 36);
    private final JTextArea descriptionArea = new JTextArea(2, 24);
    private final JTextField fileUrlField = new JTextField();
    private final JLabel submitterHint = new JLabel("Select an intervention.");
    private final JTextField reviewerIdField = new JTextField();
    private final JTextArea reviewCommentArea = new JTextArea(2, 20);

    private final JButton refreshButton = new JButton("Refresh");
    private final JButton submitButton = new JButton("Submit Evidence");
    private final JButton approveButton = new JButton("Approve");
    private final JButton rejectButton = new JButton("Reject");
    private final JLabel statusLabel =
            new JLabel("Loading interventions and evidence...");

    private boolean busy;
    private boolean snapshotStale = true;
    private boolean synchronizingData;

    public EvidencePanel(
            EvidenceRemote evidenceService,
            InterventionRemote interventionService
    ) {
        this.evidenceService = Objects.requireNonNull(evidenceService);
        this.interventionService = Objects.requireNonNull(interventionService);

        buildInterface();
        refreshData();
    }

    private void buildInterface() {
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel controls = new JPanel(new BorderLayout(8, 6));
        JPanel selection = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
        selection.add(new JLabel("Intervention:"));
        interventionSelector.setRenderer(new InterventionRenderer());
        interventionSelector.setPreferredSize(new Dimension(420, 26));
        selection.add(interventionSelector);
        selection.add(refreshButton);
        controls.add(selection, BorderLayout.NORTH);
        controls.add(statusLabel, BorderLayout.SOUTH);

        evidenceList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        evidenceList.setCellRenderer(new EvidenceRenderer());

        detailsArea.setEditable(false);
        detailsArea.setLineWrap(true);
        detailsArea.setWrapStyleWord(true);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        reviewCommentArea.setLineWrap(true);
        reviewCommentArea.setWrapStyleWord(true);

        JPanel evidencePanel = new JPanel(new BorderLayout(6, 6));
        evidencePanel.setBorder(new TitledBorder("Evidence for Intervention"));
        evidencePanel.add(new JScrollPane(evidenceList), BorderLayout.CENTER);

        JPanel detailsPanel = new JPanel(new BorderLayout());
        detailsPanel.setBorder(new TitledBorder("Selected Evidence"));
        detailsPanel.add(new JScrollPane(detailsArea), BorderLayout.CENTER);

        JSplitPane dataSplit = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT,
                evidencePanel,
                detailsPanel
        );
        dataSplit.setResizeWeight(0.42);

        JPanel forms = new JPanel(new GridLayout(1, 2, 8, 0));
        forms.add(createSubmissionForm());
        forms.add(createReviewForm());

        add(controls, BorderLayout.NORTH);
        add(dataSplit, BorderLayout.CENTER);
        add(forms, BorderLayout.SOUTH);

        refreshButton.addActionListener(event -> refreshData());
        submitButton.addActionListener(event -> submitEvidence());
        approveButton.addActionListener(event -> reviewEvidence(true));
        rejectButton.addActionListener(event -> reviewEvidence(false));
        interventionSelector.addActionListener(event -> {
            if (!synchronizingData) {
                loadEvidenceForSelection();
            }
        });
        evidenceList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !synchronizingData) {
                displaySelectedEvidence();
                updateActionState();
            }
        });
    }

    private JPanel createSubmissionForm() {
        JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
        panel.setBorder(new TitledBorder("Submit Evidence"));
        panel.add(new JLabel("Description:"));
        panel.add(new JScrollPane(descriptionArea));
        panel.add(new JLabel("File URL (metadata only):"));
        panel.add(fileUrlField);
        panel.add(new JLabel("Submitter ID:"));
        panel.add(submitterHint);
        panel.add(new JLabel());
        panel.add(submitButton);
        return panel;
    }

    private JPanel createReviewForm() {
        JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
        panel.setBorder(new TitledBorder("Review Pending Evidence"));
        panel.add(new JLabel("Reviewer ID (not authenticated):"));
        panel.add(reviewerIdField);
        panel.add(new JLabel("Review comment:"));
        panel.add(new JScrollPane(reviewCommentArea));
        panel.add(new JLabel("Required for rejection only."));
        panel.add(new JLabel("Approval comments are not stored."));
        panel.add(new JLabel("Server checks reviewer membership."));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 4, 0));
        buttons.add(approveButton);
        buttons.add(rejectButton);
        panel.add(buttons);
        return panel;
    }

    private void refreshData() {
        if (busy) {
            return;
        }

        Long selectedInterventionId = selectedInterventionId();
        Long selectedEvidenceId = selectedEvidenceId();
        setBusy(true, "Refreshing interventions and evidence...");

        new SwingWorker<PanelData, Void>() {
            @Override
            protected PanelData doInBackground() throws Exception {
                return loadData(selectedInterventionId, selectedEvidenceId);
            }

            @Override
            protected void done() {
                try {
                    PanelData data = get();
                    applyData(data);
                    snapshotStale = false;
                    if (data.interventions().isEmpty()) {
                        setStatus("No interventions are available.");
                    } else if (data.evidence().isEmpty()) {
                        setStatus("Data refreshed. No evidence for this intervention.");
                    } else {
                        setStatus("Interventions and evidence refreshed.");
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    markDataStale();
                    setStatus("Refresh was interrupted. Refresh before making changes.");
                } catch (ExecutionException exception) {
                    markDataStale();
                    setStatus(
                            "Refresh failed; the displayed data is stale. "
                                    + errorMessage(exception)
                    );
                } finally {
                    setBusy(false, null);
                }
            }
        }.execute();
    }

    private PanelData loadData(
            Long requestedInterventionId,
            Long requestedEvidenceId
    ) throws RemoteException {
        List<Intervention> interventions =
                interventionService.getAllInterventions();
        Intervention selectedIntervention = findIntervention(
                interventions,
                requestedInterventionId
        );
        List<Evidence> evidence = selectedIntervention == null
                ? List.of()
                : evidenceService.getEvidenceByInterventionId(
                        selectedIntervention.getId()
                );
        Long selectedEvidence = findEvidenceId(evidence, requestedEvidenceId);
        return new PanelData(
                interventions,
                evidence,
                selectedIntervention == null
                        ? null
                        : selectedIntervention.getId(),
                selectedEvidence
        );
    }

    private void loadEvidenceForSelection() {
        if (busy) {
            return;
        }

        Intervention intervention = selectedIntervention();
        clearEvidenceList();
        if (intervention == null || intervention.getId() == null) {
            displaySelectedEvidence();
            updateSubmitterHint();
            updateActionState();
            return;
        }

        boolean wasStale = snapshotStale;
        Long interventionId = intervention.getId();
        setBusy(true, "Loading evidence for intervention #" + interventionId + "...");

        new SwingWorker<List<Evidence>, Void>() {
            @Override
            protected List<Evidence> doInBackground() throws Exception {
                return evidenceService.getEvidenceByInterventionId(interventionId);
            }

            @Override
            protected void done() {
                try {
                    applyEvidence(get(), null);
                    snapshotStale = wasStale;
                    if (snapshotStale) {
                        setStatus(
                                "Evidence loaded, but the full snapshot remains stale. "
                                        + "Refresh before making changes."
                        );
                    } else {
                        setStatus(evidenceModel.isEmpty()
                                ? "No evidence submitted for this intervention."
                                : "Evidence loaded for intervention #"
                                        + interventionId + ".");
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    markDataStale();
                    setStatus(
                            "Evidence loading was interrupted. Refresh before making changes."
                    );
                } catch (ExecutionException exception) {
                    markDataStale();
                    setStatus(
                            "Could not load evidence; displayed data is stale. "
                                    + errorMessage(exception)
                    );
                } finally {
                    setBusy(false, null);
                }
            }
        }.execute();
    }

    private void submitEvidence() {
        if (busy) {
            return;
        }

        Intervention intervention = selectedIntervention();
        if (intervention == null || intervention.getId() == null
                || intervention.getAssignedAgentId() == null) {
            setStatus("Select an intervention with an assigned agent.");
            return;
        }

        String description = descriptionArea.getText().trim();
        String fileUrl = fileUrlField.getText().trim();
        if (description.isBlank() || fileUrl.isBlank()) {
            setStatus("Enter both a description and a file URL.");
            return;
        }

        Evidence evidence;
        try {
            evidence = new Evidence(
                    intervention.getId(),
                    intervention.getAssignedAgentId(),
                    description,
                    fileUrl
            );
        } catch (IllegalArgumentException exception) {
            setStatus("Evidence is invalid: " + errorMessage(exception));
            return;
        }

        runMutation(
                "Evidence submission",
                "Submitting evidence...",
                intervention.getId(),
                null,
                () -> evidenceService.submitEvidence(evidence),
                true
        );
    }

    private void reviewEvidence(boolean approved) {
        if (busy) {
            return;
        }

        Intervention intervention = selectedIntervention();
        Evidence evidence = evidenceList.getSelectedValue();
        if (intervention == null || evidence == null
                || evidence.getId() == null
                || evidence.getStatus() != EvidenceStatus.PENDING) {
            setStatus("Select pending evidence to review.");
            return;
        }

        Long reviewerId;
        try {
            reviewerId = parsePositiveId(reviewerIdField.getText(), "Reviewer ID");
        } catch (IllegalArgumentException exception) {
            setStatus(errorMessage(exception));
            return;
        }

        String comment = reviewCommentArea.getText().trim();
        if (!approved && comment.isBlank()) {
            setStatus("A nonblank comment is required to reject evidence.");
            return;
        }

        Long interventionId = intervention.getId();
        Long evidenceId = evidence.getId();
        runMutation(
                approved ? "Evidence approval" : "Evidence rejection",
                approved ? "Approving evidence..." : "Rejecting evidence...",
                interventionId,
                evidenceId,
                () -> {
                    evidenceService.reviewEvidence(
                            evidenceId,
                            reviewerId,
                            approved,
                            comment
                    );
                    return null;
                },
                false
        );
    }

    private void runMutation(
            String actionName,
            String pendingMessage,
            Long interventionId,
            Long evidenceId,
            Mutation mutation,
            boolean clearSubmissionFields
    ) {
        setBusy(true, pendingMessage);
        new SwingWorker<MutationResult, Void>() {
            @Override
            protected MutationResult doInBackground() throws Exception {
                Evidence submittedEvidence = mutation.execute();
                Long evidenceToSelect = submittedEvidence == null
                        ? evidenceId
                        : submittedEvidence.getId();
                try {
                    return new MutationResult(
                            submittedEvidence,
                            loadData(interventionId, evidenceToSelect),
                            null
                    );
                } catch (Exception refreshFailure) {
                    return new MutationResult(
                            submittedEvidence,
                            null,
                            refreshFailure
                    );
                }
            }

            @Override
            protected void done() {
                try {
                    MutationResult result = get();
                    if (clearSubmissionFields) {
                        descriptionArea.setText("");
                        fileUrlField.setText("");
                    }
                    if (result.refreshFailure() == null) {
                        applyData(result.data());
                        if (result.submittedEvidence() != null) {
                            displaySubmittedEvidence(
                                    interventionId,
                                    result.submittedEvidence()
                            );
                        }
                        snapshotStale = false;
                        setStatus(actionName + " succeeded; intervention and evidence data refreshed.");
                    } else {
                        markDataStale();
                        if (result.submittedEvidence() != null) {
                            displaySubmittedEvidence(
                                    interventionId,
                                    result.submittedEvidence()
                            );
                        }
                        setStatus(
                                actionName
                                        + " succeeded, but refresh failed. "
                                        + "Displayed data is stale; refresh before more changes. "
                                        + errorMessage(result.refreshFailure())
                        );
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    markDataStale();
                    setStatus(
                            actionName
                                    + " result could not be confirmed. Refresh before making changes."
                    );
                } catch (ExecutionException exception) {
                    markDataStale();
                    setStatus(
                            actionName + " failed or could not be confirmed. "
                                    + errorMessage(exception)
                    );
                } finally {
                    setBusy(false, null);
                }
            }
        }.execute();
    }

    private void applyData(PanelData data) {
        synchronizingData = true;
        try {
            interventionModel.removeAllElements();
            for (Intervention intervention : data.interventions()) {
                interventionModel.addElement(intervention);
            }
            Intervention selectedIntervention = findIntervention(
                    data.interventions(),
                    data.selectedInterventionId()
            );
            interventionSelector.setSelectedItem(selectedIntervention);

            evidenceModel.clear();
            for (Evidence evidence : data.evidence()) {
                evidenceModel.addElement(evidence);
            }
            Evidence selectedEvidence = findEvidence(
                    data.evidence(),
                    data.selectedEvidenceId()
            );
            evidenceList.setSelectedValue(selectedEvidence, false);
        } finally {
            synchronizingData = false;
        }
        displaySelectedEvidence();
        updateSubmitterHint();
        updateActionState();
    }

    private void applyEvidence(List<Evidence> evidence, Long selectedEvidenceId) {
        synchronizingData = true;
        try {
            evidenceModel.clear();
            for (Evidence item : evidence) {
                evidenceModel.addElement(item);
            }
            evidenceList.setSelectedValue(
                    findEvidence(evidence, selectedEvidenceId),
                    false
            );
        } finally {
            synchronizingData = false;
        }
        displaySelectedEvidence();
        updateActionState();
    }

    private void clearEvidenceList() {
        synchronizingData = true;
        try {
            evidenceModel.clear();
            evidenceList.clearSelection();
        } finally {
            synchronizingData = false;
        }
        displaySelectedEvidence();
        updateActionState();
    }

    private void displaySubmittedEvidence(
            Long interventionId,
            Evidence submittedEvidence
    ) {
        Intervention current = selectedIntervention();
        if (current == null || !interventionId.equals(current.getId())) {
            return;
        }
        boolean alreadyDisplayed = false;
        for (int index = 0; index < evidenceModel.size(); index++) {
            if (submittedEvidence.getId().equals(
                    evidenceModel.get(index).getId()
            )) {
                alreadyDisplayed = true;
                break;
            }
        }
        if (!alreadyDisplayed) {
            synchronizingData = true;
            try {
                evidenceModel.add(0, submittedEvidence);
                evidenceList.setSelectedValue(submittedEvidence, false);
            } finally {
                synchronizingData = false;
            }
        }
        displaySelectedEvidence();
        updateActionState();
    }

    private void displaySelectedEvidence() {
        Evidence evidence = evidenceList.getSelectedValue();
        if (evidence == null) {
            detailsArea.setText(evidenceModel.isEmpty()
                    ? "No evidence is available for this intervention."
                    : "Select evidence to view its details.");
            return;
        }

        StringBuilder details = new StringBuilder()
                .append("Evidence ID: ").append(evidence.getId())
                .append("\nIntervention ID: ")
                .append(evidence.getInterventionId())
                .append("\nStatus: ").append(evidence.getStatus())
                .append("\nSubmitter ID: ").append(evidence.getSubmittedByUserId())
                .append("\nSubmitted: ").append(evidence.getSubmittedAt())
                .append("\nDescription:\n").append(evidence.getDescription())
                .append("\n\nFile URL metadata:\n").append(evidence.getFileUrl());
        if (evidence.getReviewedByUserId() != null) {
            details.append("\n\nReviewer ID: ")
                    .append(evidence.getReviewedByUserId());
        }
        if (evidence.getReviewedAt() != null) {
            details.append("\nReviewed: ").append(evidence.getReviewedAt());
        }
        if (evidence.getReviewComment() != null
                && !evidence.getReviewComment().isBlank()) {
            details.append("\nReview comment:\n")
                    .append(evidence.getReviewComment());
        }
        detailsArea.setText(details.toString());
        detailsArea.setCaretPosition(0);
    }

    private void updateSubmitterHint() {
        Intervention intervention = selectedIntervention();
        if (intervention == null) {
            submitterHint.setText("Select an intervention.");
        } else if (intervention.getAssignedAgentId() == null) {
            submitterHint.setText("No assigned agent.");
        } else {
            submitterHint.setText(
                    "#" + intervention.getAssignedAgentId()
                            + " (supplied ID; not authenticated)"
            );
        }
    }

    private void updateActionState() {
        boolean canMutate = !busy && !snapshotStale;
        Intervention intervention = selectedIntervention();
        Evidence evidence = evidenceList.getSelectedValue();
        boolean canSubmit = canMutate
                && intervention != null
                && intervention.getId() != null
                && intervention.getAssignedAgentId() != null;
        boolean pendingEvidence = evidence != null
                && evidence.getStatus() == EvidenceStatus.PENDING;

        refreshButton.setEnabled(!busy);
        interventionSelector.setEnabled(!busy && interventionModel.getSize() > 0);
        evidenceList.setEnabled(!busy);
        descriptionArea.setEnabled(canSubmit);
        fileUrlField.setEnabled(canSubmit);
        submitButton.setEnabled(canSubmit);
        reviewerIdField.setEnabled(canMutate && pendingEvidence);
        reviewCommentArea.setEnabled(canMutate && pendingEvidence);
        approveButton.setEnabled(canMutate && pendingEvidence);
        rejectButton.setEnabled(canMutate && pendingEvidence);
    }

    private void setBusy(boolean busy, String message) {
        this.busy = busy;
        if (message != null) {
            setStatus(message);
        }
        updateSubmitterHint();
        updateActionState();
    }

    private void markDataStale() {
        snapshotStale = true;
        updateActionState();
    }

    private void setStatus(String message) {
        statusLabel.setText(message);
        statusLabel.setToolTipText(message);
    }

    private Long selectedInterventionId() {
        Intervention intervention = selectedIntervention();
        return intervention == null ? null : intervention.getId();
    }

    private Long selectedEvidenceId() {
        Evidence evidence = evidenceList.getSelectedValue();
        return evidence == null ? null : evidence.getId();
    }

    private Intervention selectedIntervention() {
        return (Intervention) interventionSelector.getSelectedItem();
    }

    private static Intervention findIntervention(
            List<Intervention> interventions,
            Long requestedId
    ) {
        if (requestedId != null) {
            for (Intervention intervention : interventions) {
                if (requestedId.equals(intervention.getId())) {
                    return intervention;
                }
            }
        }
        return interventions.isEmpty() ? null : interventions.get(0);
    }

    private static Evidence findEvidence(
            List<Evidence> evidence,
            Long requestedId
    ) {
        if (requestedId != null) {
            for (Evidence item : evidence) {
                if (requestedId.equals(item.getId())) {
                    return item;
                }
            }
        }
        return evidence.isEmpty() ? null : evidence.get(0);
    }

    private static Long findEvidenceId(
            List<Evidence> evidence,
            Long requestedId
    ) {
        Evidence selected = findEvidence(evidence, requestedId);
        return selected == null ? null : selected.getId();
    }

    private static Long parsePositiveId(String value, String label) {
        try {
            long id = Long.parseLong(value.trim());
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

    private static String errorMessage(Throwable failure) {
        Throwable cause = failure instanceof ExecutionException
                && failure.getCause() != null
                ? failure.getCause()
                : failure;
        String message = cause.getMessage();
        String validationMessage = null;
        if (cause instanceof RemoteException remoteException
                && remoteException.getCause() != null) {
            Throwable remoteCause = remoteException.getCause();
            if (remoteCause instanceof IllegalArgumentException
                    || remoteCause instanceof IllegalStateException) {
                validationMessage = remoteCause.getMessage();
            }
        }
        if (message != null) {
            int nestedCause = message.indexOf("; nested exception is:");
            if (nestedCause >= 0) {
                message = message.substring(0, nestedCause);
            }
        }
        if (validationMessage != null && !validationMessage.isBlank()) {
            message = message == null || message.isBlank()
                    ? validationMessage
                    : message + " " + validationMessage;
        }
        return message == null || message.isBlank()
                ? cause.getClass().getSimpleName()
                : message;
    }

    private record PanelData(
            List<Intervention> interventions,
            List<Evidence> evidence,
            Long selectedInterventionId,
            Long selectedEvidenceId
    ) {
    }

    private record MutationResult(
            Evidence submittedEvidence,
            PanelData data,
            Exception refreshFailure
    ) {
    }

    @FunctionalInterface
    private interface Mutation {
        Evidence execute() throws Exception;
    }

    private static final class InterventionRenderer
            extends DefaultListCellRenderer {

        @Override
        public Component getListCellRendererComponent(
                JList<?> list,
                Object value,
                int index,
                boolean isSelected,
                boolean cellHasFocus
        ) {
            super.getListCellRendererComponent(
                    list,
                    value,
                    index,
                    isSelected,
                    cellHasFocus
            );
            if (value instanceof Intervention intervention) {
                setText(
                        "#" + intervention.getId()
                                + " - " + intervention.getDescription()
                                + " [" + intervention.getStatus() + "]"
                );
            }
            return this;
        }
    }

    private static final class EvidenceRenderer
            extends DefaultListCellRenderer {

        @Override
        public Component getListCellRendererComponent(
                JList<?> list,
                Object value,
                int index,
                boolean isSelected,
                boolean cellHasFocus
        ) {
            super.getListCellRendererComponent(
                    list,
                    value,
                    index,
                    isSelected,
                    cellHasFocus
            );
            if (value instanceof Evidence evidence) {
                setText(
                        "#" + evidence.getId()
                                + " - " + evidence.getStatus()
                                + " - submitter #" + evidence.getSubmittedByUserId()
                                + " - " + evidence.getSubmittedAt()
                );
            }
            return this;
        }
    }
}
