package com.example.clandestinely.data.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.PropertyName;
import com.google.firebase.firestore.ServerTimestamp;

import java.util.ArrayList;
import java.util.List;

/** users/{uid} — one document per signed-in user, including guests. Saved to Firestore as is. */
public class UserProfile {
    @DocumentId public String uid = "";              // the document ID, not saved as a field
    public String displayName = "";
    public String email;                             // null for guests
    @PropertyName("isGuest") public boolean guest;   // saved as "isGuest"
    @ServerTimestamp public Timestamp createdAt;     // filled in by the server
    @ServerTimestamp public Timestamp updatedAt;     // filled in by the server
    public List<String> usualLocations = new ArrayList<>();
    public Health health = new Health();
    public UserSettings settings = new UserSettings();
    public AlertPrefs alertPrefs = new AlertPrefs();
    public List<String> fcmTokens = new ArrayList<>();
}
