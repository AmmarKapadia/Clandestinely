package com.example.clandestinely.data.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

import java.util.ArrayList;
import java.util.List;

/** tips_cache/{cacheKey} — a saved tip shared by all users (FR3.1). */
public class TipCacheEntry {
    @DocumentId public String key = "";
    public List<String> states = new ArrayList<>();
    public String timeSlot = "";
    public List<String> sensitivities = new ArrayList<>();
    public String text = "";
    public String source = Schema.SOURCE_RULE;
    public String model;             // e.g. "gemini (Firebase AI Logic)"; null for rule tips
    public Timestamp createdAt;
    public Timestamp expiresAt;
}
