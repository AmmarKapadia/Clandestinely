package com.example.clandestinely.data.model;

import android.util.Log;

import androidx.annotation.Nullable;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.GeoPoint;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** hazard_reports/{reportId} — one reported hazard (FR5.1–5.3). */
public class HazardReport {
    @DocumentId public String id = "";
    public String category = Schema.CATEGORY_OTHER;
    public String description;
    public String photoPath;         // always null: photos aren't available on our tier
    public GeoPoint location;
    public String nearestEdgeId;
    public String reportedBy = "";
    public Timestamp createdAt;
    public Timestamp expiresAt;
    public int confirmCount;

    /** Reads one report. Null if it can't be read, so one bad document can't crash the app. */
    @Nullable
    public static HazardReport from(DocumentSnapshot doc) {
        try {
            return doc.toObject(HazardReport.class);
        } catch (RuntimeException e) {
            Log.w("HazardReport", "Skipped unreadable report " + doc.getId(), e);
            return null;
        }
    }

    /** True if the report should still show on the map at {@code nowMillis}. */
    public boolean isActiveAt(long nowMillis) {
        return expiresAt != null && TimeUtil.toMillis(expiresAt) > nowMillis;
    }

    /** Path segments routing should avoid (FR4.3). */
    public static Set<String> blockedEdgeIds(List<HazardReport> reports, long nowMillis) {
        Set<String> edges = new HashSet<>();
        for (HazardReport report : reports) {
            if (report.isActiveAt(nowMillis) && report.nearestEdgeId != null) edges.add(report.nearestEdgeId);
        }
        return edges;
    }
}
