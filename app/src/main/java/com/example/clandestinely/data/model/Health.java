package com.example.clandestinely.data.model;

/** users/{uid}.health — the user's health sensitivities (FR6.2). Saved to Firestore as is. */
public class Health {

    /** Firestore field names, for updating a single flag (UserRepository.updateHealthFlag). */
    public static final String FIELD_ASTHMA = "asthma";
    public static final String FIELD_HEAT_SENSITIVE = "heatSensitive";
    public static final String FIELD_UV_SENSITIVE = "uvSensitive";

    public boolean asthma;
    public boolean heatSensitive;
    public boolean uvSensitive;
    public boolean mobilityLimited;

    /** Firestore needs an empty constructor. */
    public Health() {
    }

    public Health(boolean asthma, boolean heatSensitive, boolean uvSensitive, boolean mobilityLimited) {
        this.asthma = asthma;
        this.heatSensitive = heatSensitive;
        this.uvSensitive = uvSensitive;
        this.mobilityLimited = mobilityLimited;
    }
}
