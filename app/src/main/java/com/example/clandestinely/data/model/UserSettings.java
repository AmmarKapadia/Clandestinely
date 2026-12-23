package com.example.clandestinely.data.model;

/** users/{uid}.settings — language and text size (FR6.3). Saved to Firestore as is. */
public class UserSettings {
    public String language = "en";      // "en" or "ms"
    public String textSize = "normal";  // "normal" or "large"
}
