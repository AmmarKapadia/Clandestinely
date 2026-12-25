package com.example.clandestinely.ui.home;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.fragment.app.Fragment;

import com.example.clandestinely.R;
import com.google.android.material.button.MaterialButton;

public class EmergencyInfo {

    //M7: Emergency Info Screen (Static, Offline, Tap To Call)
    public static final String PHONE_UM_SECURITY = "0379677777";
    public static final String PHONE_EMERGENCY_999 = "999";
    public static final String PHONE_AMBULANCE = "0379492898";
    public static final String PHONE_CLINIC = "0379673212";
    public static final String PHONE_BOMBA = "0322824444";
    public static final String PHONE_JPPHB = "0379673999";

    public interface CallCallback {
        void onCallRequested(String phoneNumber);
    }

    private EmergencyInfo() {}

    /** Each tap-to-call view and the number it dials. */
    private static final int[] CALL_VIEW_IDS = {
            R.id.btnCallSecurity, R.id.btnCall999, R.id.cardAmbulance,
            R.id.cardClinic, R.id.cardBomba, R.id.cardJpphb};
    private static final String[] CALL_NUMBERS = {
            PHONE_UM_SECURITY, PHONE_EMERGENCY_999, PHONE_AMBULANCE,
            PHONE_CLINIC, PHONE_BOMBA, PHONE_JPPHB};

    /** Each SOP header and the body it expands or collapses. */
    private static final int[][] SOP_HEADER_BODY_IDS = {
            {R.id.sopHeaderLightning, R.id.sopBodyLightning},
            {R.id.sopHeaderTrees, R.id.sopBodyTrees},
            {R.id.sopHeaderFlood, R.id.sopBodyFlood},
            {R.id.sopHeaderHeat, R.id.sopBodyHeat},
            {R.id.sopHeaderHaze, R.id.sopBodyHaze}};

    public static void setupEmergencyFeatures(Fragment fragment, View rootView, CallCallback callCallback) {
        if (fragment == null || rootView == null) return;

        for (int i = 0; i < CALL_VIEW_IDS.length; i++) {
            View view = rootView.findViewById(CALL_VIEW_IDS[i]);
            String number = CALL_NUMBERS[i];
            if (view != null) {
                view.setOnClickListener(v -> callCallback.onCallRequested(number));
            }
        }

        setupSopToggles(rootView);
        stackSosButtonsIfCramped(rootView);
    }

    public static void startDialIntent(Fragment fragment, String phoneNumber) {
        if (fragment == null || !fragment.isAdded() || phoneNumber == null) return;
        Context context = fragment.requireContext();
        Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phoneNumber));
        try {
            fragment.startActivity(dialIntent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, context.getString(R.string.emergency_no_dialer, phoneNumber), Toast.LENGTH_LONG).show();
        }
    }

    /**
     * With very large text (or the longer BM labels) a word like "SECURITY" no longer
     * fits in a half-width button and gets split across lines. When that happens,
     * put the two SOS buttons one above the other so each gets the full width.
     */
    private static void stackSosButtonsIfCramped(View rootView) {
        LinearLayout row = rootView.findViewById(R.id.layout_sos_buttons);
        if (row == null) return;
        row.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                if (right - left == 0) return; // not measured yet
                row.removeOnLayoutChangeListener(this);
                if (!labelsFit(row)) row.post(() -> stack(row));
            }
        });
    }

    /** True if every word of every button label fits on one line beside the icon. */
    private static boolean labelsFit(LinearLayout row) {
        for (int i = 0; i < row.getChildCount(); i++) {
            MaterialButton button = (MaterialButton) row.getChildAt(i);
            int iconWidth = button.getIcon() == null ? 0
                    : button.getIcon().getBounds().width() + button.getIconPadding();
            int room = button.getWidth() - button.getPaddingStart() - button.getPaddingEnd() - iconWidth;
            for (String word : button.getText().toString().split(" ")) {
                if (button.getPaint().measureText(word) > room) return false;
            }
        }
        return true;
    }

    private static void stack(LinearLayout row) {
        int gap = Math.round(12 * row.getResources().getDisplayMetrics().density);
        row.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < row.getChildCount(); i++) {
            View button = row.getChildAt(i);
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) button.getLayoutParams();
            params.width = LinearLayout.LayoutParams.MATCH_PARENT;
            params.weight = 0;
            params.setMarginStart(0);
            params.setMarginEnd(0);
            params.topMargin = i == 0 ? 0 : gap;
            button.setLayoutParams(params);
        }
    }

    private static void setupSopToggles(View rootView) {
        for (int[] ids : SOP_HEADER_BODY_IDS) {
            View header = rootView.findViewById(ids[0]);
            View body = rootView.findViewById(ids[1]);
            if (header != null && body != null) {
                showArrowState(header, body);
                header.setOnClickListener(v -> {
                    body.setVisibility(body.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                    showArrowState(header, body);
                });
            }
        }
    }

    /**
     * Points the arrow up when the card is open and says "Collapse" instead of "Expand",
     * so TalkBack users can tell whether a card is open.
     */
    private static void showArrowState(View header, View body) {
        if (!(header instanceof ViewGroup)) return;
        ViewGroup row = (ViewGroup) header;
        View last = row.getChildAt(row.getChildCount() - 1);
        if (!(last instanceof ImageView)) return;
        boolean open = body.getVisibility() == View.VISIBLE;
        last.setRotation(open ? 180f : 0f);
        last.setContentDescription(header.getContext().getString(
                open ? R.string.emergency_sop_collapse : R.string.emergency_sop_expand));
    }
}
