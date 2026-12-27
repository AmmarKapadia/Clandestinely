package com.example.clandestinely.data.local;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.example.clandestinely.data.model.CurrentWeather;
import com.example.clandestinely.data.model.DailyWeather;
import com.example.clandestinely.data.model.HourlyWeather;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The last weather and forecast, saved on the phone so they still show offline (NFR2). */
public class WeatherCache {

    private final SharedPreferences prefs;
    private final Gson gson = new Gson();
    private static final String KEY_CURRENT = "current_weather";
    private static final String KEY_HOURLY = "hourly_forecast";
    private static final String KEY_DAILY = "daily_forecast";

    public WeatherCache(Context context) {
        prefs = context.getApplicationContext()
                .getSharedPreferences("weather_cache",Context.MODE_PRIVATE);
    }

    public void save(CurrentWeather currentWeather) {
        String json = gson.toJson(currentWeather);  // objects --> json
        prefs.edit()
                .putString(KEY_CURRENT, json)
                .apply();
    }

    public CurrentWeather load() {
        return read(KEY_CURRENT, CurrentWeather.class);
    }

    public void saveHourly(List<HourlyWeather> hours) {
        prefs.edit().putString(KEY_HOURLY, gson.toJson(hours)).apply();
    }

    public void saveDaily(List<DailyWeather> days) {
        prefs.edit().putString(KEY_DAILY, gson.toJson(days)).apply();
    }

    /** The saved hours, as they were when saved. Empty if there are none. */
    public List<HourlyWeather> loadHourly() {
        HourlyWeather[] hours = read(KEY_HOURLY, HourlyWeather[].class);
        return hours != null ? Arrays.asList(hours) : new ArrayList<>();
    }

    /** The saved days, as they were when saved. Empty if there are none. */
    public List<DailyWeather> loadDaily() {
        DailyWeather[] days = read(KEY_DAILY, DailyWeather[].class);
        return days != null ? Arrays.asList(days) : new ArrayList<>();
    }

    /** Null if nothing is saved or it can't be read. */
    private <T> T read(String key, Class<T> type) {
        String json = prefs.getString(key, null);
        if (json == null) {
            return null;
        }
        try {
            return gson.fromJson(json, type);
        } catch (JsonSyntaxException e) {
            Log.w("WeatherCache", "Cached weather unreadable", e);
            return null;
        }
    }
}
