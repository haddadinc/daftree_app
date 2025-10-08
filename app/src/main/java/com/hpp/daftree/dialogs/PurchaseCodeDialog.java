package com.hpp.daftree.dialogs;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.hpp.daftree.R;
import com.hpp.daftree.utils.LicenseManager;

public class PurchaseCodeDialog extends DialogFragment {

    private LicenseManager licenseManager;
    private String generatedCode;

    public static PurchaseCodeDialog newInstance() {
        return new PurchaseCodeDialog();
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Initialize the single, unified LicenseManager
        licenseManager = new LicenseManager(requireContext());
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        View view = LayoutInflater.from(getContext()).inflate(R.layout.dialog_purchase_code, null);


        TextView instructionsTextView = view.findViewById(R.id.tv_instructions);
        TextView codeTextView = view.findViewById(R.id.tv_purchase_code);
        Button copyButton = view.findViewById(R.id.btn_copy_code);
        Button whatsappButton = view.findViewById(R.id.btn_whatsapp);
        Button closeButton = view.findViewById(R.id.btn_close);

        generatedCode = licenseManager.generateUniquePurchaseCode();
        if (generatedCode != null) {
            codeTextView.setText(generatedCode);
        } else {
            codeTextView.setText(R.string.error_generating_code);
            copyButton.setEnabled(false);
            whatsappButton.setEnabled(false);
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String email = user != null ? user.getEmail() : getString(R.string.not_specified);
        String instructions = getString(R.string.purchase_code_instructions_part1) + "\n\n" +
                getString(R.string.account_email_label, email) + "\n\n" +
                getString(R.string.purchase_instructions_title) + "\n" +
                getString(R.string.purchase_instruction_step1) + "\n" +
                getString(R.string.purchase_instruction_step2) + "\n" +
                getString(R.string.purchase_instruction_step3) + "\n" +
                getString(R.string.purchase_instruction_step4) + "\n\n" +
                getString(R.string.license_price_lifetime) + "\n" +
                getString(R.string.device_usage_limit) + "\n\n" +
                getString(R.string.note_auto_logout);

        instructionsTextView.setText(instructions);
        copyButton.setOnClickListener(v -> copyCodeToClipboard());
        whatsappButton.setOnClickListener(v -> sendToWhatsApp());
        closeButton.setOnClickListener(v -> {
            // Don't sign out automatically, it's a bad user experience.
            // Let the user decide when to sign out.
            dismiss();
        });

        // ... Set up instructions TextView as before ...

        return new MaterialAlertDialogBuilder(requireContext())
                .setView(view)
                .setCancelable(true) // Allow dismissing
                .create();
    }

    private void copyCodeToClipboard() {
        if (generatedCode == null) return;

        ClipboardManager clipboard = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText(getString(R.string.purchase_code_label), generatedCode);
        clipboard.setPrimaryClip(clip);

        Toast.makeText(getContext(), R.string.code_copied_success, Toast.LENGTH_SHORT).show();
        dismiss(); // Dismiss after copying
    }

    private void sendToWhatsApp() {
        if (generatedCode == null) return;

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String email = user != null ? user.getEmail() : getString(R.string.not_specified);

        String message = getString(R.string.whatsapp_greeting) + "\n\n" +
                getString(R.string.whatsapp_purchase_request) + "\n\n" +
                getString(R.string.account_email_label, email) + "\n" +
                getString(R.string.purchase_code_label_whatsapp, generatedCode) + "\n\n" +
                getString(R.string.whatsapp_payment_details_request) + "\n\n" +
                getString(R.string.whatsapp_thank_you);

        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            // Replace with actual WhatsApp number
            intent.setData(Uri.parse("https://wa.me/967734249712?text=" + Uri.encode(message)));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(getContext(), R.string.whatsapp_not_found, Toast.LENGTH_SHORT).show();
        }
    }
}