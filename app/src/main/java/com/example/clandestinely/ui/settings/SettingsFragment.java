package com.example.clandestinely.ui.settings;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.clandestinely.R;
import com.example.clandestinely.data.model.AlertPrefs;
import com.example.clandestinely.data.model.UserProfile;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.util.Locale;

/**
 * M6 Weather alerts screen (opened from Profile): which alerts to get, rain warning time and
 * quiet hours (FR2.3). Language, text size and sign-out live on the Profile screens.
 */
public class SettingsFragment extends Fragment {

    /** Rain warning choices in minutes. FR2.1 default is 60. */
    private static final int[] LEAD_MINUTES = {30, 60, 90, 120};

    private SettingsViewModel viewModel;
    private MaterialSwitch switchRain, switchHeat, switchHaze;
    private TextInputLayout leadLayout;
    private MaterialAutoCompleteTextView leadTime;
    private MaterialButton quietStart, quietEnd, quietClear;
    private TextView guestNote;

    /** The prefs currently on screen. Edited in place, then saved. */
    private AlertPrefs prefs = new AlertPrefs();

    public SettingsFragment() {
        super(R.layout.fragment_settings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        guestNote = view.findViewById(R.id.settings_guest_note);
        switchRain = view.findViewById(R.id.settings_switch_rain);
        switchHeat = view.findViewById(R.id.settings_switch_heat);
        switchHaze = view.findViewById(R.id.settings_switch_haze);
        leadLayout = view.findViewById(R.id.settings_lead_layout);
        leadTime = view.findViewById(R.id.settings_lead_time);
        quietStart = view.findViewById(R.id.settings_quiet_start);
        quietEnd = view.findViewById(R.id.settings_quiet_end);
        quietClear = view.findViewById(R.id.settings_quiet_clear);

        String[] leadLabels = new String[LEAD_MINUTES.length];
        for (int i = 0; i < LEAD_MINUTES.length; i++) {
            leadLabels[i] = getString(R.string.settings_lead_minutes, LEAD_MINUTES[i]);
        }
        leadTime.setSimpleItems(leadLabels);

        viewModel = new ViewModelProvider(this).get(SettingsViewModel.class);
        view.findViewById(R.id.btnBack).setOnClickListener(v ->
                requireActivity().getOnBackPressedDispatcher().onBackPressed());
        viewModel.getProfile().observe(getViewLifecycleOwner(), this::showProfile);
        viewModel.getSaveFailed().observe(getViewLifecycleOwner(), failed -> {
            if (Boolean.TRUE.equals(failed)) {
                Toast.makeText(requireContext(), R.string.settings_save_failed, Toast.LENGTH_SHORT).show();
                viewModel.onSaveErrorShown();
            }
        });
    }

    /** Fills the screen from the profile, then hooks up the listeners (so filling it doesn't save). */
    private void showProfile(UserProfile profile) {
        boolean editable = !profile.guest;
        prefs = profile.alertPrefs != null ? profile.alertPrefs : new AlertPrefs();

        guestNote.setVisibility(editable ? View.GONE : View.VISIBLE);
        for (View v : new View[]{switchRain, switchHeat, switchHaze, leadLayout, quietStart, quietEnd, quietClear}) {
            v.setEnabled(editable);
        }

        switchRain.setOnCheckedChangeListener(null);
        switchHeat.setOnCheckedChangeListener(null);
        switchHaze.setOnCheckedChangeListener(null);
        switchRain.setChecked(prefs.rain);
        switchHeat.setChecked(prefs.heat);
        switchHaze.setChecked(prefs.haze);
        leadTime.setText(getString(R.string.settings_lead_minutes, prefs.rainLeadMinutes), false);
        showQuietHours();

        if (!editable) return;

        switchRain.setOnCheckedChangeListener((b, checked) -> {
            prefs.rain = checked;
            save();
        });
        switchHeat.setOnCheckedChangeListener((b, checked) -> {
            prefs.heat = checked;
            save();
        });
        switchHaze.setOnCheckedChangeListener((b, checked) -> {
            prefs.haze = checked;
            save();
        });
        leadTime.setOnItemClickListener((parent, item, position, id) -> {
            prefs.rainLeadMinutes = LEAD_MINUTES[position];
            save();
        });
        quietStart.setOnClickListener(v -> pickTime(prefs.quietStart, true));
        quietEnd.setOnClickListener(v -> pickTime(prefs.quietEnd, false));
        quietClear.setOnClickListener(v -> {
            prefs.quietStart = null;
            prefs.quietEnd = null;
            showQuietHours();
            save();
        });
    }

    private void showQuietHours() {
        quietStart.setText(prefs.quietStart != null ? prefs.quietStart : getString(R.string.settings_quiet_off));
        quietEnd.setText(prefs.quietEnd != null ? prefs.quietEnd : getString(R.string.settings_quiet_off));
    }

    /** Opens a 24-hour time picker. Quiet hours only work once both start and end are set. */
    private void pickTime(@Nullable String current, boolean isStart) {
        if (getChildFragmentManager().isStateSaved()) return;   // the app is already closing
        int hour = isStart ? 23 : 7;   // suggested 23:00–07:00 when nothing is set yet
        int minute = 0;
        if (current != null && current.matches("\\d{2}:\\d{2}")) {
            hour = Integer.parseInt(current.substring(0, 2));
            minute = Integer.parseInt(current.substring(3));
        }
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_24H)
                .setHour(hour)
                .setMinute(minute)
                .setTitleText(isStart ? R.string.settings_quiet_start : R.string.settings_quiet_end)
                .build();
        picker.addOnPositiveButtonClickListener(v -> {
            String time = String.format(Locale.US, "%02d:%02d", picker.getHour(), picker.getMinute());
            if (isStart) {
                prefs.quietStart = time;
            } else {
                prefs.quietEnd = time;
            }
            showQuietHours();
            save();
        });
        picker.show(getChildFragmentManager(), "quiet_time");
    }

    private void save() {
        viewModel.saveAlertPrefs(prefs);
    }
}
