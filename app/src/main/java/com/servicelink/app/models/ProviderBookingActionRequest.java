package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/**
 * Request body for provider booking rejection and status transition endpoints.
 */
public class ProviderBookingActionRequest {

    @SerializedName("status")
    private final String status;

    @SerializedName("reason")
    private final String reason;

    @SerializedName("note")
    private final String note;

    @SerializedName("completion_note")
    private final String completionNote;

    @SerializedName("evidence")
    private final List<DisputeApiDtos.EvidencePayload> evidence;

    public static ProviderBookingActionRequest reject(String reason) {
        return new ProviderBookingActionRequest(null, reason, null, null, null);
    }

    public static ProviderBookingActionRequest statusUpdate(String status, String note) {
        return new ProviderBookingActionRequest(status, null, note, null, null);
    }

    public static ProviderBookingActionRequest completeWithEvidence(
            String completionNote,
            List<DisputeApiDtos.EvidencePayload> evidence
    ) {
        return new ProviderBookingActionRequest("Completed", null, completionNote, completionNote, evidence);
    }

    private ProviderBookingActionRequest(
            String status,
            String reason,
            String note,
            String completionNote,
            List<DisputeApiDtos.EvidencePayload> evidence
    ) {
        this.status = status;
        this.reason = reason;
        this.note = note;
        this.completionNote = completionNote;
        this.evidence = evidence;
    }
}
