package com.example.clandestinely.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.clandestinely.data.model.DailyWeather;
import com.example.clandestinely.data.model.ForecastResponse;
import com.example.clandestinely.data.model.HourlyWeather;
import com.google.gson.Gson;

import org.junit.Test;

import java.util.Collections;
import java.util.List;

/** Open-Meteo sometimes leaves gaps (null) in its lists. They used to crash the app. */
public class WeatherRepositoryTest {

    private static ForecastResponse forecast(String rain) {
        return new Gson().fromJson("{'current':{'time':'2026-12-22T15:15'},"
                + "'hourly':{'time':['2026-12-22T14:00','2026-12-22T15:00','2026-12-22T16:00','2026-12-22T17:00'],"
                + "'temperature_2m':[30,31,32,33],'apparent_temperature':[35,36,37,38],"
                + "'precipitation_probability':" + rain + ",'weather_code':[1,2,3,95],"
                + "'relative_humidity_2m':[70,71,72,73]},"
                + "'daily':{'time':['2026-12-22','2026-12-23'],'weather_code':[1,2],"
                + "'temperature_2m_max':[33,34],'temperature_2m_min':[24,null],"
                + "'apparent_temperature_max':[38,39],'precipitation_probability_max':[40,50],"
                + "'temperature_2m_mean':[28,29],'apparent_temperature_mean':[31,32],"
                + "'relative_humidity_2m_mean':[80,81]}}", ForecastResponse.class);
    }

    @Test
    public void hours_startAtTheCurrentHour() {
        List<HourlyWeather> hours = WeatherRepository.toHours(forecast("[10,20,30,40]"),
                Collections.singletonMap("2026-12-22T16:00", 120));
        assertEquals(3, hours.size());
        assertEquals("2026-12-22T15:00", hours.get(0).time);
        assertTrue(hours.get(0).isCurrentHour);
        assertFalse(hours.get(1).isCurrentHour);
        assertEquals(20, hours.get(0).precipitation_probability);
        assertEquals(WeatherRepository.AQI_UNAVAILABLE, hours.get(0).usAqi);
        assertEquals(120, hours.get(1).usAqi);
    }

    @Test
    public void hours_withAGapAreSkipped() {
        List<HourlyWeather> hours = WeatherRepository.toHours(forecast("[10,20,null,40]"), null);
        assertEquals(2, hours.size());
        assertEquals("2026-12-22T17:00", hours.get(1).time);
    }

    @Test
    public void hours_missingOrShortListsDontCrash() {
        assertTrue(WeatherRepository.toHours(forecast("null"), null).isEmpty());
        assertEquals(1, WeatherRepository.toHours(forecast("[10,20]"), null).size());
        ForecastResponse noTime = forecast("[10,20,30,40]");
        noTime.current.time = null;
        assertTrue(WeatherRepository.toHours(noTime, null).isEmpty());
    }

    @Test
    public void days_withAGapAreSkipped() {
        List<DailyWeather> days = WeatherRepository.toDays(forecast("[10,20,30,40]"),
                Collections.singletonMap("2026-12-22T09:00", 88));
        assertEquals(1, days.size());
        assertTrue(days.get(0).isToday);
        assertEquals(88, days.get(0).usAqiMax);
    }

    @Test
    public void savedHours_dropThePastAndMoveTheCurrentHour() {
        List<HourlyWeather> saved = WeatherRepository.toHours(forecast("[10,20,30,40]"), null);
        List<HourlyWeather> hours = WeatherRepository.hoursFrom(saved, "2026-12-22T16");
        assertEquals(2, hours.size());
        assertEquals("2026-12-22T16:00", hours.get(0).time);
        assertTrue(hours.get(0).isCurrentHour);
        assertFalse(hours.get(1).isCurrentHour);
        assertEquals(30, hours.get(0).precipitation_probability);
        assertTrue(WeatherRepository.hoursFrom(saved, "2026-12-23T00").isEmpty());
    }

    @Test
    public void savedDays_dropThePastAndMoveToday() {
        ForecastResponse forecast = forecast("[10,20,30,40]");
        forecast.daily.temperature_2m_min.set(1, 25.0);   // fill the gap so both days are kept
        List<DailyWeather> saved = WeatherRepository.toDays(forecast, null);
        assertEquals(2, WeatherRepository.daysFrom(saved, "2026-12-22").size());
        List<DailyWeather> days = WeatherRepository.daysFrom(saved, "2026-12-23");
        assertEquals(1, days.size());
        assertTrue(days.get(0).isToday);
        assertTrue(WeatherRepository.daysFrom(saved, "2026-12-24").isEmpty());
    }
}
