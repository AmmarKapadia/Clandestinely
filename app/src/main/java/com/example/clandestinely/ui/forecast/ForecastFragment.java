package com.example.clandestinely.ui.forecast;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;

import com.example.clandestinely.R;
import com.example.clandestinely.data.model.CurrentWeather;
import com.example.clandestinely.data.model.Schema;
import com.example.clandestinely.data.repository.WeatherRepository;
import com.example.clandestinely.data.weather.WeatherClassifier;
import com.example.clandestinely.ui.home.WeatherViewModel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** M1 forecast: a row of hours, or of 7 days once "Daily Forecast" is tapped, with AQI and rain cards below. */
public class ForecastFragment extends Fragment {

    private static final String ARG_DAILY = "daily";

    // The column tapped in the row, or null = now (the cards show the current weather).
    @Nullable
    private ForecastAdapter.Column selected;

    public ForecastFragment() {
        super(R.layout.forecast_fragment);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        boolean daily = getArguments() != null && getArguments().getBoolean(ARG_DAILY);

        // Tapping a column shows that hour or day in the AQI and rain cards.
        ForecastAdapter adapter = new ForecastAdapter(column -> {
            selected = column;
            showAqiAndRain(view, column.weather);
        });
        ((RecyclerView) view.findViewById(R.id.RVForecast)).setAdapter(adapter);

        WeatherViewModel viewModel = new ViewModelProvider(requireActivity()).get(WeatherViewModel.class);
        viewModel.refreshIfOld();
        if (daily) {
            viewModel.getDaily().observe(getViewLifecycleOwner(), days -> show(adapter, days, ForecastAdapter.Column::of));
        } else {
            viewModel.getHourly().observe(getViewLifecycleOwner(), hours -> show(adapter, hours, ForecastAdapter.Column::of));
        }
        // Keep showing the tapped column if the weather refreshes after a tap.
        viewModel.getWeather().observe(getViewLifecycleOwner(), w ->
                showAqiAndRain(view, selected != null ? selected.weather : w));

        setUpTab(view.findViewById(R.id.buttonHourly), daily, false);
        setUpTab(view.findViewById(R.id.buttonDaily), daily, true);
    }

    /** Fills the row. The selection goes back to the current hour (or today). */
    private <T> void show(ForecastAdapter adapter, List<T> rows, Function<T, ForecastAdapter.Column> toColumn) {
        if (rows == null) return;
        List<ForecastAdapter.Column> columns = new ArrayList<>();
        for (T row : rows) columns.add(toColumn.apply(row));
        adapter.submit(columns);
        selected = null;
    }

    /** The open tab is solid and does nothing; the other one is faded and switches the row. */
    private void setUpTab(View tab, boolean showingDaily, boolean opensDaily) {
        tab.setAlpha(showingDaily == opensDaily ? 1f : 0.7f);
        if (showingDaily == opensDaily) return;
        tab.setOnClickListener(v -> {
            if (getParentFragmentManager().isStateSaved()) return;   // the app is already closing
            ForecastFragment other = new ForecastFragment();
            Bundle args = new Bundle();
            args.putBoolean(ARG_DAILY, opensDaily);
            other.setArguments(args);
            getParentFragmentManager().beginTransaction().replace(R.id.fragment_container, other).commit();
        });
    }

    /** Middle card = AQI, bottom card = rain chance. Emojis follow WeatherClassifier's states. */
    private static void showAqiAndRain(View root, CurrentWeather w) {
        if (w == null) return;
        List<String> states = WeatherClassifier.classify(w);
        Context context = root.getContext();
        TextView aqiEmoji = root.findViewById(R.id.TVAqiEmoji);
        TextView aqi = root.findViewById(R.id.TVForecastAqi);
        TextView aqiSummary = root.findViewById(R.id.TVAqiSummary);

        if (w.usAqi == WeatherRepository.AQI_UNAVAILABLE) {
            aqi.setText(R.string.home_aqi_unavailable);
            aqiEmoji.setText("");
            aqiSummary.setText("");
        } else {
            aqi.setText(context.getString(R.string.home_aqi, w.usAqi));
            if (states.contains(Schema.STATE_HAZE_UNHEALTHY)) {
                aqiEmoji.setText(R.string.emoji_haze_unhealthy);
                aqiSummary.setText(R.string.aqicard_haze_unhealthy);
            } else if (states.contains(Schema.STATE_HAZE_SENSITIVE)) {
                aqiEmoji.setText(R.string.emoji_haze_sensitive);
                aqiSummary.setText(R.string.aqicard_haze_sensitive);
            } else {
                aqiEmoji.setText(R.string.emoji_air_good);   // below AQI_SENSITIVE
                aqiSummary.setText(R.string.aqicard_haze_healthy);
            }
        }

        // Bottom card: rain chance, humidity and the rain/storm emoji.
        TextView rainEmoji = root.findViewById(R.id.TVRainEmoji);
        TextView rain = root.findViewById(R.id.TVForecastRain);
        TextView humidity = root.findViewById(R.id.TVForecastHumidity);

        rain.setText(context.getString(R.string.home_rain_chance, w.precipitation_probability));
        humidity.setText(context.getString(R.string.home_humidity, w.humidity));
        if (states.contains(Schema.STATE_THUNDERSTORM)) {
            rainEmoji.setText(R.string.emoji_thunderstorm);
        } else if (states.contains(Schema.STATE_RAIN)) {
            rainEmoji.setText(R.string.emoji_rain);
        } else {
            rainEmoji.setText(R.string.emoji_normal);
        }
    }
}
