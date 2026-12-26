package com.example.clandestinely.ui.home;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.example.clandestinely.data.local.WeatherCache;
import com.example.clandestinely.data.model.CurrentWeather;
import com.example.clandestinely.data.model.DailyWeather;
import com.example.clandestinely.data.model.HourlyWeather;
import com.example.clandestinely.data.remote.ApiClient;
import com.example.clandestinely.data.repository.WeatherRepository;

import java.util.List;

/** The weather for Home and Forecast. Shared through the activity, so switching tabs reuses it. */
public class WeatherViewModel extends AndroidViewModel {

    private final WeatherRepository weatherRepository;

    public WeatherViewModel(@NonNull Application application) {
        super(application);
        weatherRepository = new WeatherRepository(ApiClient.getWeatherApi(),
                ApiClient.getHazeApi(), new WeatherCache(application));
    }

    public LiveData<CurrentWeather> getWeather() {
        return weatherRepository.getWeather();
    }

    public LiveData<List<HourlyWeather>> getHourly() {
        return weatherRepository.getHourly();
    }

    public LiveData<List<DailyWeather>> getDaily() {
        return weatherRepository.getDaily();
    }

    /** True while fresh weather is being fetched. */
    public LiveData<Boolean> isRefreshing() {
        return weatherRepository.isRefreshing();
    }

    /** Call when a weather screen opens. */
    public void refreshIfOld() {
        weatherRepository.refreshIfOld();
    }

    public void refresh() {
        weatherRepository.refresh();
    }
}
