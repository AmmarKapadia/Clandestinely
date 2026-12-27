package com.example.clandestinely.ui.report;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.clandestinely.R;
import com.example.clandestinely.data.model.Schema;
import com.example.clandestinely.data.repository.HazardRepository;
import com.example.clandestinely.ui.common.PreciseLocation;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.GeoPoint;

public class ReportHazardFragment extends Fragment {

    // How long to wait for the server before telling the user the connection is slow
    private static final long SUBMIT_TIMEOUT_MS = 15_000;

    private TextView tvLocation;
    private Spinner spinnerCategory;
    private Button btnSubmit;
    private FusedLocationProviderClient fusedClient;
    private HazardRepository repository;

    // Saved here so Submit can send them to Firebase
    private Double latitude = null;
    private Double longitude = null;

    // Shows the "Allow location?" popup and tells us the answer
    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (tvLocation == null) return;
                if (PreciseLocation.isAllowed(requireContext())) {
                    fetchLocation();
                    return;
                }
                // Approximate is too far off for a hazard pin
                tvLocation.setText(PreciseLocation.isOnlyApproximate(requireContext())
                        ? R.string.report_location_approximate : R.string.report_location_denied);
                PreciseLocation.offerSettingsIfBlocked(this);
            });

    public ReportHazardFragment() {
        super(R.layout.fragment_report_hazard);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        fusedClient = LocationServices.getFusedLocationProviderClient(requireContext());
        repository = new HazardRepository();

        tvLocation = view.findViewById(R.id.tvLocation);
        spinnerCategory = view.findViewById(R.id.spinnerCategory);
        btnSubmit = view.findViewById(R.id.btnSubmit);
        Button btnGetLocation = view.findViewById(R.id.btnGetLocation);

        btnGetLocation.setOnClickListener(v -> {
            if (PreciseLocation.isAllowed(requireContext())) {
                fetchLocation();
            } else {
                locationPermissionLauncher.launch(PreciseLocation.PERMISSIONS);
            }
        });

        btnSubmit.setOnClickListener(v -> submitReport());
    }

    private void fetchLocation() {
        if (ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        // Forget the old location, so a failed retry can't submit it
        latitude = null;
        longitude = null;
        tvLocation.setText(R.string.report_location_fetching);

        fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(location -> {
                    if (!isAdded()) return;
                    if (location == null) {
                        tvLocation.setText(R.string.report_location_failed);
                        return;
                    }
                    latitude = location.getLatitude();
                    longitude = location.getLongitude();
                    tvLocation.setText(getString(R.string.report_location_result, latitude, longitude));
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) tvLocation.setText(R.string.report_location_failed);
                });
    }

    private void submitReport() {
        // 1. Must be signed in (guests can't report)
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || user.isAnonymous()) {
            Toast.makeText(requireContext(), R.string.report_need_login, Toast.LENGTH_SHORT).show();
            return;
        }

        // 2. Must have a location
        if (latitude == null || longitude == null) {
            Toast.makeText(requireContext(), R.string.report_need_location, Toast.LENGTH_SHORT).show();
            return;
        }

        // 3. Turn the dropdown choice into the Schema value (e.g. "flood")
        String category = Schema.HAZARD_CATEGORIES.get(spinnerCategory.getSelectedItemPosition());
        GeoPoint location = new GeoPoint(latitude, longitude);

        // 4. Must be online. Otherwise Firestore keeps the report and waits, with no error.
        if (!isOnline()) {
            Toast.makeText(requireContext(), R.string.report_offline, Toast.LENGTH_LONG).show();
            return;
        }

        // 5. Send it, and block double taps while it uploads
        btnSubmit.setEnabled(false);
        Toast.makeText(requireContext(), R.string.report_submitting, Toast.LENGTH_SHORT).show();

        // Slow connection: stop waiting. Firestore keeps the report and sends it by itself later,
        // so clear the form instead of letting the user send the same report twice.
        Button submitButton = btnSubmit;
        boolean[] stoppedWaiting = {false};
        Runnable onTimeout = () -> {
            if (!isAdded()) return;
            stoppedWaiting[0] = true;
            Toast.makeText(requireContext(), R.string.report_submit_slow, Toast.LENGTH_LONG).show();
            resetForm();
        };
        submitButton.postDelayed(onTimeout, SUBMIT_TIMEOUT_MS);

        repository.submitReport(user.getUid(), category, location, null, null)
                .addOnSuccessListener(reportId -> {
                    submitButton.removeCallbacks(onTimeout);
                    if (!isAdded()) return;
                    Toast.makeText(requireContext(), R.string.report_submit_success, Toast.LENGTH_LONG).show();
                    // Already cleared after a timeout: don't wipe a new report being filled in
                    if (!stoppedWaiting[0]) resetForm();
                })
                .addOnFailureListener(e -> {
                    submitButton.removeCallbacks(onTimeout);
                    if (!isAdded()) return;
                    btnSubmit.setEnabled(true);
                    Toast.makeText(requireContext(),
                            getString(R.string.report_submit_failed, e.getMessage()),
                            Toast.LENGTH_LONG).show();
                });
    }

    private boolean isOnline() {
        ConnectivityManager manager = (ConnectivityManager)
                requireContext().getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkCapabilities network = manager.getNetworkCapabilities(manager.getActiveNetwork());
        return network != null && network.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void resetForm() {
        latitude = null;
        longitude = null;
        tvLocation.setText(R.string.report_location_none);
        spinnerCategory.setSelection(0);
        btnSubmit.setEnabled(true);
    }
}