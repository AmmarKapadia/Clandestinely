package com.example.clandestinely.tips.ai;

import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerationConfig;
import com.google.firebase.ai.type.GenerativeBackend;
import com.google.firebase.ai.type.HarmBlockThreshold;
import com.google.firebase.ai.type.HarmCategory;
import com.google.firebase.ai.type.SafetySetting;
import com.google.firebase.ai.type.Schema;
import com.google.firebase.ai.type.ThinkingConfig;
import com.google.firebase.ai.type.ThinkingLevel;

import java.util.Arrays;
import java.util.Map;

/** Sets up Gemini (Firebase AI Logic) for Smart Tips and Ask CuacaUM, which share everything but the prompt. */
public final class GeminiModel {

    /** Gemini model. If Google retires it, change this one line (see docs/ai_tip_prompt_design.md). */
    public static final String NAME = "gemini-3.5-flash-lite";

    private GeminiModel() {
    }

    /**
     * @param instruction       the system prompt
     * @param fields            the JSON fields Gemini must answer with
     * @param harassmentAndHate how strictly to block harassment and hate speech
     */
    public static GenerativeModelFutures create(String instruction, Map<String, Schema> fields,
                                                HarmBlockThreshold harassmentAndHate) {
        GenerationConfig config = new GenerationConfig.Builder()
                .setResponseMimeType("application/json")
                .setResponseSchema(Schema.obj(fields))
                .setMaxOutputTokens(1024)
                .setThinkingConfig(new ThinkingConfig.Builder().setThinkingLevel(ThinkingLevel.MINIMAL).build())
                .build();
        return GenerativeModelFutures.from(FirebaseAI.getInstance(GenerativeBackend.googleAI()).generativeModel(
                NAME, config,
                Arrays.asList(
                        new SafetySetting(HarmCategory.HARASSMENT, harassmentAndHate, null),
                        new SafetySetting(HarmCategory.HATE_SPEECH, harassmentAndHate, null),
                        new SafetySetting(HarmCategory.SEXUALLY_EXPLICIT, HarmBlockThreshold.LOW_AND_ABOVE, null),
                        new SafetySetting(HarmCategory.DANGEROUS_CONTENT, HarmBlockThreshold.MEDIUM_AND_ABOVE, null)),
                /* tools */ null, /* toolConfig */ null,
                new Content.Builder().addText(instruction).build()));
    }
}
