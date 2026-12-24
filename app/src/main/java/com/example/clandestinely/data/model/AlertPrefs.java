package com.example.clandestinely.data.model;

/** users/{uid}.alertPrefs — which alerts to send and quiet hours (FR2.1–2.3). Saved to Firestore as is. */
public class AlertPrefs {
    public boolean rain = true;      // also covers thunderstorms
    public boolean heat = true;
    public boolean haze = true;
    public int rainLeadMinutes = 60;
    public String quietStart;        // "HH:mm", e.g. "23:00", or null
    public String quietEnd;          // "HH:mm", e.g. "07:00", or null
}
