package com.example.clandestinely.ui.forecast;

import android.content.Context;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.content.res.ResourcesCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.clandestinely.R;
import com.example.clandestinely.data.model.CurrentWeather;
import com.example.clandestinely.data.model.DailyWeather;
import com.example.clandestinely.data.model.HourlyWeather;
import com.example.clandestinely.data.model.Schema;
import com.example.clandestinely.data.weather.WeatherClassifier;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** The forecast row: one item_forecast_column per hour (hourly view) or per day (daily view). */
public class ForecastAdapter extends RecyclerView.Adapter<ForecastAdapter.ColumnHolder> {

    /** What one column shows, already turned into text. */
    static final class Column {
        final String title, date;              // "3 PM" + "12 Nov", or "Thu" + "12 Nov"
        final double temperature, feelsLike;
        /** The same hour or day as a CurrentWeather, for WeatherClassifier and the AQI and rain cards. */
        final CurrentWeather weather;
        final boolean isNow;                   // the current hour, or today

        private Column(String title, String date, double temperature, double feelsLike,
                       CurrentWeather weather, boolean isNow) {
            this.title = title;
            this.date = date;
            this.temperature = temperature;
            this.feelsLike = feelsLike;
            this.weather = weather;
            this.isNow = isNow;
        }

        static Column of(HourlyWeather h) {
            Date time = parse(h.time, "yyyy-MM-dd'T'HH:mm");
            return new Column(time != null ? format(time, "h a") : h.time,
                    time != null ? format(time, "d MMM") : h.time.substring(0, Math.min(10, h.time.length())),
                    h.temperature, h.apparent_temperature,
                    new CurrentWeather(h.temperature, h.apparent_temperature, h.humidity,
                            h.precipitation_probability, h.usAqi, h.weather_code, 0),
                    h.isCurrentHour);
        }

        /** Shows the day's averages; the cards and emoji use its highest feels-like, rain chance and AQI. */
        static Column of(DailyWeather d) {
            Date date = parse(d.date, "yyyy-MM-dd");
            return new Column(date != null ? format(date, "EEE") : d.date,
                    date != null ? format(date, "d MMM") : "",
                    d.temperatureMean, d.apparentTemperatureMean,
                    new CurrentWeather(d.temperatureMax, d.apparentTemperatureMax, d.humidityMean,
                            d.precipitationProbabilityMax, d.usAqiMax, d.weather_code, 0),
                    d.isToday);
        }

        /** Null if the text isn't in the given pattern. */
        private static Date parse(String iso, String pattern) {
            try {
                return new SimpleDateFormat(pattern, Locale.US).parse(iso);
            } catch (ParseException e) {
                return null;
            }
        }

        private static String format(Date date, String pattern) {
            return new SimpleDateFormat(pattern, Locale.getDefault()).format(date);
        }
    }

    private final List<Column> columns = new ArrayList<>();
    private final Consumer<Column> onSelected;
    private int selectedPosition = 0;                   // the bold column

    /** @param onSelected called when the user taps a column */
    ForecastAdapter(Consumer<Column> onSelected) {
        this.onSelected = onSelected;
    }

    /** New data: the selection goes back to the current hour (or today). */
    void submit(List<Column> newColumns) {
        columns.clear();
        columns.addAll(newColumns);
        selectedPosition = 0;
        for (int i = 0; i < columns.size(); i++) {
            if (columns.get(i).isNow) {
                selectedPosition = i;
                break;
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ColumnHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ColumnHolder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_forecast_column, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ColumnHolder holder, int position) {
        Column column = columns.get(position);
        Context context = holder.itemView.getContext();
        holder.title.setText(column.title);
        holder.date.setText(column.date);
        holder.temp.setText(context.getString(R.string.forecast_temperature, column.temperature));
        holder.feels.setText(context.getString(R.string.forecast_feels_like, column.feelsLike));
        holder.emoji.setText(emojiFor(column.weather));

        // The selected column is bold, the rest normal.
        Typeface font = ResourcesCompat.getFont(context, position == selectedPosition
                ? R.font.abhaya_libre_semibold : R.font.abhaya_libre_regular);
        holder.title.setTypeface(font);
        holder.temp.setTypeface(font);
        holder.feels.setTypeface(font);

        holder.itemView.setOnClickListener(v -> {
            int tapped = holder.getBindingAdapterPosition();
            if (tapped == RecyclerView.NO_POSITION || tapped == selectedPosition) return;
            notifyItemChanged(selectedPosition);        // un-bold the old column
            selectedPosition = tapped;
            notifyItemChanged(tapped);                  // bold the new one
            onSelected.accept(columns.get(tapped));
        });
    }

    @Override
    public int getItemCount() {
        return columns.size();
    }

    static class ColumnHolder extends RecyclerView.ViewHolder {
        final TextView title, date, temp, feels, emoji;

        ColumnHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.TVColumnTime);
            date = itemView.findViewById(R.id.TVColumnDate);
            temp = itemView.findViewById(R.id.TVColumnTemperature);
            feels = itemView.findViewById(R.id.TVColumnFeelsLike);
            emoji = itemView.findViewById(R.id.TVColumnEmoji);
        }
    }

    /** Same rules as the Home summary (WeatherClassifier), including haze from the AQI. */
    @StringRes
    private static int emojiFor(CurrentWeather weather) {
        switch (WeatherClassifier.mostSevere(WeatherClassifier.classify(weather))) {
            case Schema.STATE_THUNDERSTORM:   return R.string.emoji_thunderstorm;
            case Schema.STATE_HAZE_UNHEALTHY: return R.string.emoji_haze_unhealthy;
            case Schema.STATE_RAIN:           return R.string.emoji_rain;
            case Schema.STATE_HEAT:           return R.string.emoji_heat;
            case Schema.STATE_HAZE_SENSITIVE: return R.string.emoji_haze_sensitive;
            default:                          return R.string.emoji_normal;
        }
    }
}
