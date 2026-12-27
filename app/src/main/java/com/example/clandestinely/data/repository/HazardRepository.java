package com.example.clandestinely.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.example.clandestinely.R;
import com.example.clandestinely.data.model.HazardExpiry;
import com.example.clandestinely.data.model.HazardReport;
import com.example.clandestinely.data.model.Schema;
import com.example.clandestinely.data.model.TimeUtil;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** hazard_reports (M5 Hazard Reporting, FR5.1–5.3). */
public class HazardRepository {

    /** Thrown when a report can't be confirmed. {@code messageId} is the reason to show the user. */
    public static class ConfirmException extends RuntimeException {
        @StringRes final int messageId;

        ConfirmException(@StringRes int messageId) {
            super("Report can't be confirmed");
            this.messageId = messageId;
        }
    }

    /** Receives the live list of active reports. */
    public interface ReportsListener {
        void onReports(@NonNull List<HazardReport> reports);

        void onError(@NonNull Exception e);
    }

    private final FirebaseFirestore db;
    private final CollectionReference reports;

    public HazardRepository() {
        this(FirestoreDb.get());
    }

    public HazardRepository(FirebaseFirestore db) {
        this.db = db;
        this.reports = db.collection(Schema.HAZARD_REPORTS);
    }

    /**
     * FR5.1: saves a new report. The Task's result is the new report's ID.
     *
     * @param nearestEdgeId the closest path segment within 30 m of {@code location} from
     *                      campus_graph.json, or null if no path is close enough (schema 4.2).
     */
    public Task<String> submitReport(@NonNull String reporterUid, @NonNull String category,
                                     @NonNull GeoPoint location, @Nullable String nearestEdgeId,
                                     @Nullable String description) {
        if (!Schema.HAZARD_CATEGORIES.contains(category)) {
            return Tasks.forException(new IllegalArgumentException("Unknown category: " + category));
        }
        DocumentReference ref = reports.document();
        Map<String, Object> data = new HashMap<>();
        data.put("category", category);
        data.put("description", cleanDescription(description));
        data.put("photoPath", null);        // photos aren't available on our tier
        data.put("location", location);
        data.put("nearestEdgeId", nearestEdgeId);
        data.put("reportedBy", reporterUid);
        data.put("createdAt", FieldValue.serverTimestamp());
        data.put("expiresAt", TimeUtil.fromMillis(HazardExpiry.initialExpiry(System.currentTimeMillis())));
        data.put("confirmCount", 0);
        return ref.set(data).continueWith(saved -> {
            if (!saved.isSuccessful()) throw saved.getException();
            return ref.getId();
        });
    }

    /**
     * FR5.2: starts listening to reports that haven't expired, soonest-to-expire first.
     * Call {@code remove()} on the result when the screen closes (e.g. in onStop).
     *
     * The list updates whenever a report is added, confirmed or deleted. A report that simply
     * runs out of time stays in the last list, so re-check {@link HazardReport#isActiveAt}
     * about once a minute.
     */
    public ListenerRegistration listenToActiveReports(@NonNull ReportsListener listener) {
        return reports
                .whereGreaterThan("expiresAt", Timestamp.now())
                .orderBy("expiresAt", Query.Direction.ASCENDING)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        listener.onError(error);
                        return;
                    }
                    long now = System.currentTimeMillis();
                    List<HazardReport> list = new ArrayList<>();
                    if (snapshot != null) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            HazardReport report = HazardReport.from(doc);
                            if (report != null && report.isActiveAt(now)) list.add(report);
                        }
                    }
                    listener.onReports(list);
                });
    }

    /**
     * FR5.3: confirms someone else's report once, adding 1 hour (capped at 10 hours and midnight).
     * If it fails, use {@link #friendlyMessage} on the exception to show the reason.
     */
    public Task<Void> confirmReport(@NonNull String reportId, @NonNull String uid) {
        DocumentReference reportRef = reports.document(reportId);
        DocumentReference confirmationRef = reportRef.collection(Schema.CONFIRMATIONS).document(uid);

        return db.runTransaction(tx -> {
            DocumentSnapshot report = tx.get(reportRef);
            boolean alreadyConfirmed = tx.get(confirmationRef).exists();

            if (!report.exists()) throw new ConfirmException(R.string.hazard_confirm_gone);
            Timestamp createdAt = report.getTimestamp("createdAt");
            Timestamp expiresAt = report.getTimestamp("expiresAt");
            if (createdAt == null || expiresAt == null) {
                throw new ConfirmException(R.string.hazard_confirm_saving);
            }
            if (uid.equals(report.getString("reportedBy"))) {
                throw new ConfirmException(R.string.hazard_confirm_own);
            }
            if (TimeUtil.toMillis(expiresAt) <= System.currentTimeMillis()) {
                throw new ConfirmException(R.string.hazard_confirm_expired);
            }
            if (alreadyConfirmed) throw new ConfirmException(R.string.hazard_confirm_already);

            long newExpiry = HazardExpiry.extendedExpiry(TimeUtil.toMillis(createdAt), TimeUtil.toMillis(expiresAt));
            Map<String, Object> changes = new HashMap<>();
            changes.put("confirmCount", FieldValue.increment(1));
            changes.put("expiresAt", TimeUtil.fromMillis(newExpiry));
            tx.update(reportRef, changes);

            Map<String, Object> confirmation = new HashMap<>();
            confirmation.put("confirmedAt", FieldValue.serverTimestamp());
            tx.set(confirmationRef, confirmation);
            return null;
        });
    }

    /** The message (string resource) to show the user for a failed confirmReport(). */
    @StringRes
    public static int friendlyMessage(@Nullable Exception e) {
        Throwable t = e;
        while (t != null) {
            if (t instanceof ConfirmException) return ((ConfirmException) t).messageId;
            t = t.getCause();
        }
        return R.string.hazard_confirm_failed;
    }

    @Nullable
    private static String cleanDescription(@Nullable String description) {
        if (description == null) return null;
        String trimmed = description.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() > 200 ? trimmed.substring(0, 200) : trimmed;
    }
}
