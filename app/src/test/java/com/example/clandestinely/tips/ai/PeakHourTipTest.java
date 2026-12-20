package com.example.clandestinely.tips.ai;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Collections;
import java.util.List;

/** Peak-hour traffic tips are kept out of the shared tips_cache and apart in memory. */
public class PeakHourTipTest {

    private static TipRequest request(String localTime, String... states) {
        List<String> list = new java.util.ArrayList<>();
        Collections.addAll(list, states);
        return new TipRequest(list, Collections.<String>emptyList(), "morning", localTime, "en",
                null, null, false, false);
    }

    @Test
    public void rainAtPeakHourMentionsTraffic() {
        assertTrue(AiTipRepository.mentionsTraffic(request("08:50", "rain")));
        assertTrue(AiTipRepository.mentionsTraffic(request("17:10", "thunderstorm")));
    }

    @Test
    public void outsidePeakHourOrWithoutRainItDoesNot() {
        assertFalse(AiTipRepository.mentionsTraffic(request("06:30", "rain")));   // same "morning" slot
        assertFalse(AiTipRepository.mentionsTraffic(request("09:05", "rain")));
        assertFalse(AiTipRepository.mentionsTraffic(request("08:00", "heat")));
    }
}
