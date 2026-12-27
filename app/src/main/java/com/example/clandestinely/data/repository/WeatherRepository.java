package com.example.clandestinely.data.repository;

import android.util.Log;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.clandestinely.data.local.WeatherCache;
import com.example.clandestinely.data.model.AirQualityResponse;
import com.example.clandestinely.data.model.CurrentWeather;
import com.example.clandestinely.data.model.DailyWeather;
import com.example.clandestinely.data.model.ForecastResponse;
import com.example.clandestinely.data.model.HazardExpiry;
import com.example.clandestinely.data.model.HourlyWeather;
import com.example.clandestinely.data.remote.OpenMeteoAirQualityApi;
import com.example.clandestinely.data.remote.OpenMeteoApi;
import com.example.clandestinely.data.weather.WeatherClassifier;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class WeatherRepository {

    private static final String TAG = "WeatherRepository";
    private final OpenMeteoApi weatherApi;
    private final OpenMeteoAirQualityApi hazeApi;
    // Public so the M2 AlertCheckWorker checks the same place.
    public static final double LAT = 3.1209;
    public static final double LON = 101.6538;
    public static final String TIMEZONE = "Asia/Kuala_Lumpur";
    private static final String CURRENT_FIELDS =
            "temperature_2m,apparent_temperature,relative_humidity_2m,weather_code";
    private static final String AQI_FIELDS = "us_aqi";
    public static final int AQI_UNAVAILABLE = -1;
    private static final String HOURLY_FIELDS =
            "precipitation_probability,temperature_2m,apparent_temperature,weather_code,"
            + "relative_humidity_2m";
    // Current hour + the next 24 hours (Open-Meteo counts the current hour as the first).
    private static final int FORECAST_HOURS = 25;
    private final WeatherCache cache;
    private final MutableLiveData<CurrentWeather> weather = new MutableLiveData<>();
    private final MutableLiveData<List<HourlyWeather>> hourly = new MutableLiveData<>();
    private static final String DAILY_FIELDS = "weather_code,temperature_2m_max,temperature_2m_min,"
            + "apparent_temperature_max,precipitation_probability_max,"
            + "temperature_2m_mean,apparent_temperature_mean,relative_humidity_2m_mean";
    private static final int FORECAST_DAYS = 7;
    private static final long FRESH_MS = 10 * 60 * 1000L;
    private final MutableLiveData<List<DailyWeather>> daily = new MutableLiveData<>();
    // True while a refresh() is waiting for Open-Meteo (drives the Home pull-to-refresh spinner).
    private final MutableLiveData<Boolean> refreshing = new MutableLiveData<>(false);

    public WeatherRepository(OpenMeteoApi weatherApi, OpenMeteoAirQualityApi hazeApi, WeatherCache cache) {
        this.weatherApi = weatherApi;
        this.hazeApi = hazeApi;
        this.cache = cache;
    }

    public LiveData<CurrentWeather> getWeather() {
        return weather;
    }

    /** The forecast row: the current hour first, then the next 24 hours. */
    public LiveData<List<HourlyWeather>> getHourly() {
        return hourly;
    }

    /** The daily forecast row: today and the next 6 days. */
    public LiveData<List<DailyWeather>> getDaily() {
        return daily;
    }

    /** True while a refresh is in progress, false once it has finished or failed. */
    public LiveData<Boolean> isRefreshing() {
        return refreshing;
    }

    /** Refreshes, unless we got complete weather for this hour less than 10 minutes ago. */
    public void refreshIfOld() {
        CurrentWeather shown = weather.getValue();
        long now = System.currentTimeMillis();
        boolean fresh = shown != null && shown.usAqi != AQI_UNAVAILABLE
                && hourly.getValue() != null && daily.getValue() != null
                && now - shown.updatedAt < FRESH_MS
                && now / HazardExpiry.HOUR_MS == shown.updatedAt / HazardExpiry.HOUR_MS;
        if (!fresh) refresh();
    }

    /**
     * Calls both OpenMeteoApi and OpenMeteoAirQualityApi
     */
    public void refresh() {
        // Already loading: let that request finish (and stop the spinner) instead of starting a second one.
        if (Boolean.TRUE.equals(refreshing.getValue())) return;
        refreshing.setValue(true);
        CurrentWeather currentWeather = cache.load();
        if (currentWeather != null) {
            weather.setValue(currentWeather); //NFR1 Instant Display
        }
        showSavedRows();
        // call Open Meteo API
        weatherApi.getForecast(LAT, LON, CURRENT_FIELDS, HOURLY_FIELDS, DAILY_FIELDS, TIMEZONE, FORECAST_HOURS, 0)
                .enqueue(new Callback<ForecastResponse>() {
                    @Override
                    public void onResponse(Call<ForecastResponse> call,
                                           Response<ForecastResponse> response) {
                        ForecastResponse forecast = response.body();

                        // 400 server error
                        if (!response.isSuccessful() || forecast == null
                                || forecast.current == null || forecast.hourly == null) {
                            Log.e(TAG, "Bad response: HTTP " + response.code());
                            refreshing.setValue(false);
                            return; // keep showing cached weather
                        }

                        // 200 OK. Show the rows now; AQI is filled in when the air quality reply arrives.
                        List<HourlyWeather> hours = toHours(forecast, null);
                        publishRows(hours, toDays(forecast, null));
                        int rainChance = !hours.isEmpty() && hours.get(0).isCurrentHour
                                ? hours.get(0).precipitation_probability : 0;   // fallback if no match
                        refreshAirQuality(forecast, rainChance);
                    }

                    @Override
                    public void onFailure(Call<ForecastResponse> call, Throwable t) {
                        // runs when there's no network / request failed
                        Log.e(TAG, "Open Meteo API Forecast request failed. Keeping cached weather.", t);
                        refreshing.setValue(false);
                    }
                });
    }

    /** Second half of refresh(): adds the air quality to the forecast that just arrived. */
    private void refreshAirQuality(ForecastResponse forecast, int rainChance) {
        hazeApi.getAirQuality(LAT, LON, AQI_FIELDS, AQI_FIELDS, TIMEZONE, FORECAST_DAYS)
                .enqueue(new Callback<AirQualityResponse>() {
                    @Override
                    public void onResponse(Call<AirQualityResponse> call, Response<AirQualityResponse> response) {
                        AirQualityResponse air = response.body();
                        if (!response.isSuccessful() || air == null || air.current == null) {
                            Log.e(TAG, "Bad AQI response: HTTP " + response.code());
                            // weather is still good, so show it without fresh AQI
                            publish(forecast.current, rainChance, fallbackAqi());
                        } else {
                            publish(forecast.current, rainChance, air.current.us_aqi);
                            // Re-publish the rows with each hour's / day's AQI.
                            Map<String, Integer> aqiByHour = toAqiMap(air.hourly);
                            if (aqiByHour != null) {
                                publishRows(toHours(forecast, aqiByHour), toDays(forecast, aqiByHour));
                            }
                        }
                        refreshing.setValue(false);
                    }

                    @Override
                    public void onFailure(Call<AirQualityResponse> call, Throwable t) {
                        Log.e(TAG, "Open Meteo Air Quality API request failed. Using fallback AQI.", t);
                        publish(forecast.current, rainChance, fallbackAqi());
                        refreshing.setValue(false);
                    }
                });
    }

    /** Builds the CurrentWeather, saves it to the cache and pushes it to the UI. */
    private void publish(ForecastResponse.Current now, int rainChance, int usAqi) {
        CurrentWeather current = new CurrentWeather(now.temperature_2m, now.apparent_temperature,
                now.relative_humidity_2m, rainChance, usAqi, now.weather_code, System.currentTimeMillis());
        cache.save(current);
        weather.setValue(current);
        CurrentWeatherStates.update(WeatherClassifier.classify(current), current);   // for the tips and Ask CuacaUM
    }

    /** NFR2: shows the saved forecast until fresh data arrives, or for as long as we're offline. */
    private void showSavedRows() {
        SimpleDateFormat hourFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH", Locale.US);
        hourFormat.setTimeZone(TimeZone.getTimeZone(TIMEZONE));
        String thisHour = hourFormat.format(new Date());
        if (hourly.getValue() == null) {
            List<HourlyWeather> hours = hoursFrom(cache.loadHourly(), thisHour);
            if (!hours.isEmpty()) {
                hourly.setValue(hours);
                CurrentWeatherStates.updateHourly(hours);   // so Ask CuacaUM can still answer
            }
        }
        if (daily.getValue() == null) {
            List<DailyWeather> days = daysFrom(cache.loadDaily(), thisHour.substring(0, 10));
            if (!days.isEmpty()) daily.setValue(days);
        }
    }

    /** Saved hours without the ones that have passed. thisHour: "2026-11-12T15". */
    static List<HourlyWeather> hoursFrom(List<HourlyWeather> saved, String thisHour) {
        List<HourlyWeather> hours = new ArrayList<>();
        for (HourlyWeather h : saved) {
            // The times are "yyyy-MM-ddTHH:mm", so text order is time order.
            if (h == null || h.time == null || h.time.compareTo(thisHour) < 0) continue;
            hours.add(new HourlyWeather(h.time, h.temperature, h.apparent_temperature,
                    h.precipitation_probability, h.weather_code, h.humidity, h.usAqi,
                    h.time.startsWith(thisHour)));
        }
        return hours;
    }

    /** Saved days without the ones that have passed. today: "2026-11-12". */
    static List<DailyWeather> daysFrom(List<DailyWeather> saved, String today) {
        List<DailyWeather> days = new ArrayList<>();
        for (DailyWeather d : saved) {
            if (d == null || d.date == null || d.date.compareTo(today) < 0) continue;
            days.add(new DailyWeather(d.date, d.temperatureMax, d.temperatureMin, d.apparentTemperatureMax,
                    d.precipitationProbabilityMax, d.weather_code, d.temperatureMean,
                    d.apparentTemperatureMean, d.humidityMean, d.usAqiMax, d.date.equals(today)));
        }
        return days;
    }

    /** Saves the forecast rows and pushes them to the UI. An empty row means the data was missing: keep the old one. */
    private void publishRows(List<HourlyWeather> hours, List<DailyWeather> days) {
        if (hours.isEmpty()) Log.e(TAG, "Hourly data missing; forecast row not updated.");
        else {
            cache.saveHourly(hours);
            hourly.setValue(hours);
            CurrentWeatherStates.updateHourly(hours);   // for the tips and Ask CuacaUM, whichever screen is open
        }
        if (days.isEmpty()) Log.e(TAG, "Daily data missing; daily forecast not updated.");
        else {
            cache.saveDaily(days);
            daily.setValue(days);
        }
    }

    /**
     * The hours from the current one onwards. Open-Meteo can leave gaps (null), and an hour with a
     * gap is skipped. Empty if the current hour isn't in the reply.
     * aqiByHour: hourly AQI keyed by time, or null if not fetched yet (AQI then unavailable).
     */
    static List<HourlyWeather> toHours(ForecastResponse forecast, @Nullable Map<String, Integer> aqiByHour) {
        List<HourlyWeather> hours = new ArrayList<>();
        ForecastResponse.Hourly h = forecast.hourly;
        String now = forecast.current.time;
        if (now == null || now.length() < 13 || h.time == null) return hours;
        String currentHour = now.substring(0, 13);      // "2026-11-12T15"

        boolean started = false;
        for (int i = 0; i < h.time.size(); i++) {
            String time = h.time.get(i);
            if (time == null) continue;
            boolean isCurrent = !started && time.startsWith(currentHour);
            started |= isCurrent;
            if (!started) continue;

            Double temperature = at(h.temperature_2m, i);
            Double feelsLike = at(h.apparent_temperature, i);
            Integer rain = at(h.precipitation_probability, i);
            Integer code = at(h.weather_code, i);
            Integer humidity = at(h.relative_humidity_2m, i);
            if (temperature == null || feelsLike == null || rain == null || code == null || humidity == null) continue;
            hours.add(new HourlyWeather(time, temperature, feelsLike, rain, code, humidity,
                    aqiAt(aqiByHour, time), isCurrent));
        }
        return hours;
    }

    /** At most FORECAST_DAYS days, today first. A day with a gap (null) in its data is skipped. */
    static List<DailyWeather> toDays(ForecastResponse forecast, @Nullable Map<String, Integer> aqiByHour) {
        List<DailyWeather> days = new ArrayList<>();
        ForecastResponse.Daily d = forecast.daily;
        if (d == null || d.time == null) return days;
        for (int i = 0; i < Math.min(FORECAST_DAYS, d.time.size()); i++) {
            String date = d.time.get(i);
            Double max = at(d.temperature_2m_max, i);
            Double min = at(d.temperature_2m_min, i);
            Double feelsMax = at(d.apparent_temperature_max, i);
            Integer rain = at(d.precipitation_probability_max, i);
            Integer code = at(d.weather_code, i);
            Double mean = at(d.temperature_2m_mean, i);
            Double feelsMean = at(d.apparent_temperature_mean, i);
            Integer humidity = at(d.relative_humidity_2m_mean, i);
            if (date == null || max == null || min == null || feelsMax == null || rain == null
                    || code == null || mean == null || feelsMean == null || humidity == null) continue;
            boolean isToday = forecast.current.time != null && forecast.current.time.startsWith(date);
            days.add(new DailyWeather(date, max, min, feelsMax, rain, code, mean, feelsMean, humidity,
                    worstAqiOfDay(aqiByHour, date), isToday));
        }
        return days;
    }

    /** The value at {@code i}, or null if the list is missing, too short or has a gap there. */
    @Nullable
    public static <T> T at(@Nullable List<T> list, int i) {
        return list != null && i < list.size() ? list.get(i) : null;
    }

    /** Hourly AQI as time → value, skipping hours with no forecast. Null if the reply has none. */
    @Nullable
    private static Map<String, Integer> toAqiMap(@Nullable AirQualityResponse.Hourly h) {
        if (h == null || h.time == null || h.us_aqi == null) return null;
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < Math.min(h.time.size(), h.us_aqi.size()); i++) {
            if (h.time.get(i) != null && h.us_aqi.get(i) != null) map.put(h.time.get(i), h.us_aqi.get(i));
        }
        return map;
    }

    /** AQI for one hour ("2026-11-12T15:00"), or AQI_UNAVAILABLE. */
    private static int aqiAt(@Nullable Map<String, Integer> aqiByHour, String time) {
        if (aqiByHour == null) return AQI_UNAVAILABLE;
        Integer aqi = aqiByHour.get(time);
        return aqi != null ? aqi : AQI_UNAVAILABLE;
    }

    /** Daily AQI = the day's worst (highest) hour. AQI_UNAVAILABLE if no hour has a value. */
    private static int worstAqiOfDay(@Nullable Map<String, Integer> aqiByHour, String date) {
        if (aqiByHour == null) return AQI_UNAVAILABLE;
        int worst = AQI_UNAVAILABLE;
        for (Map.Entry<String, Integer> e : aqiByHour.entrySet()) {
            if (e.getKey().startsWith(date + "T")) worst = Math.max(worst, e.getValue());
        }
        return worst;
    }

    // AQI to use when the air quality call fails: last cached value, or -1 = unavailable.
    private int fallbackAqi() {
        CurrentWeather cached = cache.load();
        return cached != null ? cached.usAqi : AQI_UNAVAILABLE;
    }
}
