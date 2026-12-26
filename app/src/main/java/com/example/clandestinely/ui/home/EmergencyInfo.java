package com.example.clandestinely.ui.home;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.ColorRes;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.clandestinely.R;
import com.google.android.material.button.MaterialButton;

public class EmergencyInfo {

    //M7: Emergency Info Screen (Static, Offline, Tap To Call)
    private static final String PHONE_UM_SECURITY = "0379677777";
    private static final String PHONE_EMERGENCY_999 = "999";
    private static final String PHONE_AMBULANCE = "0379492898";
    private static final String PHONE_CLINIC = "0379673212";
    private static final String PHONE_BOMBA = "0322824444";
    private static final String PHONE_JPPHB = "0379673999";

    /** Each hazard guide: title and text. The first one starts open. */
    private static final int[][] SOPS = {
            {R.string.emergency_sop_lightning_title, R.string.emergency_sop_lightning_body},
            {R.string.emergency_sop_trees_title, R.string.emergency_sop_trees_body},
            {R.string.emergency_sop_flood_title, R.string.emergency_sop_flood_body},
            {R.string.emergency_sop_heat_title, R.string.emergency_sop_heat_body},
            {R.string.emergency_sop_haze_title, R.string.emergency_sop_haze_body}};

    private EmergencyInfo() {}

    /** Fills in the emergency part of Home and makes every number tap-to-call. */
    public static void setUp(Fragment fragment, View root) {
        root.findViewById(R.id.btnCallSecurity).setOnClickListener(v -> dial(fragment, PHONE_UM_SECURITY));
        root.findViewById(R.id.btnCall999).setOnClickListener(v -> dial(fragment, PHONE_EMERGENCY_999));
        stackSosButtonsIfCramped(root.findViewById(R.id.layout_sos_buttons));

        LinearLayout contacts = root.findViewById(R.id.emergency_contacts);
        // The "_desc" texts are what TalkBack reads out, e.g. "U M" instead of "um".
        addContact(fragment, contacts, PHONE_AMBULANCE, R.color.danger, R.string.emergency_ambulance_call,
                R.string.emergency_ambulance_name, R.string.emergency_ambulance_name,
                R.string.emergency_ambulance_detail, R.string.emergency_ambulance_detail);
        addContact(fragment, contacts, PHONE_CLINIC, R.color.accent, R.string.emergency_clinic_call,
                R.string.emergency_clinic_name, R.string.emergency_clinic_name_desc,
                R.string.emergency_clinic_detail, R.string.emergency_clinic_detail);
        addContact(fragment, contacts, PHONE_BOMBA, R.color.warning, R.string.emergency_bomba_call,
                R.string.emergency_bomba_name, R.string.emergency_bomba_name,
                R.string.emergency_bomba_detail, R.string.emergency_bomba_detail);
        addContact(fragment, contacts, PHONE_JPPHB, R.color.accent, R.string.emergency_jpphb_call,
                R.string.emergency_jpphb_name, R.string.emergency_jpphb_name_desc,
                R.string.emergency_jpphb_detail, R.string.emergency_jpphb_detail_desc);

        LinearLayout sops = root.findViewById(R.id.emergency_sops);
        for (int i = 0; i < SOPS.length; i++) addSop(fragment, sops, SOPS[i][0], SOPS[i][1], i == 0);
    }

    private static void addContact(Fragment fragment, LinearLayout list, String number, @ColorRes int iconColor,
                                   @StringRes int call, @StringRes int name, @StringRes int nameSpoken,
                                   @StringRes int detail, @StringRes int detailSpoken) {
        View card = fragment.getLayoutInflater().inflate(R.layout.item_emergency_contact, list, false);
        TextView nameText = card.findViewById(R.id.contact_name);
        nameText.setText(name);
        nameText.setContentDescription(fragment.getString(nameSpoken));
        TextView detailText = card.findViewById(R.id.contact_detail);
        detailText.setText(detail);
        detailText.setContentDescription(fragment.getString(detailSpoken));
        ImageView icon = card.findViewById(R.id.contact_icon);
        icon.setImageTintList(ContextCompat.getColorStateList(card.getContext(), iconColor));
        icon.setContentDescription(fragment.getString(call));
        card.setOnClickListener(v -> dial(fragment, number));
        list.addView(card);
    }

    /** Opens the phone app with the number filled in. */
    private static void dial(Fragment fragment, String number) {
        try {
            fragment.startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(fragment.requireContext(),
                    fragment.getString(R.string.emergency_no_dialer, number), Toast.LENGTH_LONG).show();
        }
    }

    private static void addSop(Fragment fragment, LinearLayout list, @StringRes int title, @StringRes int text,
                               boolean open) {
        View card = fragment.getLayoutInflater().inflate(R.layout.item_emergency_sop, list, false);
        ((TextView) card.findViewById(R.id.sop_title)).setText(title);
        TextView body = card.findViewById(R.id.sop_body);
        body.setText(text);
        View arrow = card.findViewById(R.id.sop_arrow);
        showOpen(body, arrow, open);
        card.findViewById(R.id.sop_header).setOnClickListener(v ->
                showOpen(body, arrow, body.getVisibility() != View.VISIBLE));
        list.addView(card);
    }

    /**
     * Opens or closes a guide. The arrow points up when it's open and says "Collapse" instead of
     * "Expand", so TalkBack users can tell too.
     */
    private static void showOpen(View body, View arrow, boolean open) {
        body.setVisibility(open ? View.VISIBLE : View.GONE);
        arrow.setRotation(open ? 180f : 0f);
        arrow.setContentDescription(arrow.getContext().getString(
                open ? R.string.emergency_sop_collapse : R.string.emergency_sop_expand));
    }

    /**
     * With very large text (or the longer BM labels) a word like "SECURITY" no longer
     * fits in a half-width button and gets split across lines. When that happens,
     * put the two SOS buttons one above the other so each gets the full width.
     */
    private static void stackSosButtonsIfCramped(LinearLayout row) {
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
}
