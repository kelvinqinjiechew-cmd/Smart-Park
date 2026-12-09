package com.example.smartpark;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

public class ParkingPaymentActivity extends AppCompatActivity {

    public static final String EXTRA_LOT_ID = "lot_id";
    public static final String EXTRA_DESTINATION = "destination";
    public static final String EXTRA_DISTANCE = "distance";

    private DatabaseHelper db;
    private long userId;
    private long lotId;

    private DatabaseHelper.ParkingLot lot;
    private DatabaseHelper.Permit permit;

    private TextView tvBack;
    private TextView tvLotName;
    private TextView tvLotInfo;
    private TextView tvLotSpaces;
    private TextView tvPermitBox;
    private TextView tvFee;
    private TextView btnConfirm;

    private LinearLayout layoutPayment;
    private LinearLayout layoutFee;

    private EditText etPlate;
    private RadioGroup rgHours;
    private RadioGroup rgPayment;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_parking_payment);

        db = new DatabaseHelper(this);

        userId = new SessionManager(this).getUserId();
        lotId = getIntent().getLongExtra(EXTRA_LOT_ID, -1);

        initialiseViews();

        tvBack.setOnClickListener(v -> returnToMenu());

        loadParkingLot();

        if (lot == null) {
            return;
        }

        checkParkingPermit();

        rgHours.setOnCheckedChangeListener(
                (group, checkedId) -> updateFee()
        );

        btnConfirm.setOnClickListener(v -> onConfirmClicked());
    }

    private void initialiseViews() {

        tvBack = findViewById(R.id.tvBack);
        tvLotName = findViewById(R.id.tvLotName);
        tvLotInfo = findViewById(R.id.tvLotInfo);
        tvLotSpaces = findViewById(R.id.tvLotSpaces);
        tvPermitBox = findViewById(R.id.tvPermitBox);
        tvFee = findViewById(R.id.tvFee);
        btnConfirm = findViewById(R.id.btnConfirm);

        layoutPayment = findViewById(R.id.layoutPayment);
        layoutFee = findViewById(R.id.layoutFee);

        etPlate = findViewById(R.id.etPlate);
        rgHours = findViewById(R.id.rgHours);
        rgPayment = findViewById(R.id.rgPayment);
    }

    private void loadParkingLot() {

        if (lotId == -1) {
            showErrorAndReturn("Invalid parking lot.");
            return;
        }

        lot = db.getLot(lotId);

        if (lot == null) {
            showErrorAndReturn("Parking lot could not be found.");
            return;
        }

        tvLotName.setText(lot.name);
        tvLotInfo.setText(lot.description);

        tvLotSpaces.setText(
                "Available spaces: " + lot.freeSpaces
                        + " / " + lot.totalSpaces
        );
    }

    private void checkParkingPermit() {

        permit = db.getPermit(
                userId,
                DatabaseHelper.CURRENT_SEMESTER
        );

        if (permit != null) {

            tvPermitBox.setVisibility(View.VISIBLE);

            tvPermitBox.setText(
                    "Active Parking Permit\n"
                            + "Plate: " + permit.plate + "\n"
                            + "Vehicle: " + permit.vehicleType + "\n"
                            + "Semester: " + permit.semester
            );

            layoutPayment.setVisibility(View.GONE);
            layoutFee.setVisibility(View.GONE);

            btnConfirm.setText("Confirm Parking");

        } else {

            tvPermitBox.setVisibility(View.GONE);

            layoutPayment.setVisibility(View.VISIBLE);
            layoutFee.setVisibility(View.VISIBLE);

            btnConfirm.setText("Pay & Confirm Parking");

            updateFee();
        }
    }

    private int getSelectedHours() {

        int selectedId = rgHours.getCheckedRadioButtonId();

        if (selectedId == R.id.rbHour2) {
            return 2;
        }

        if (selectedId == R.id.rbHour3) {
            return 3;
        }

        if (selectedId == R.id.rbHour4) {
            return 4;
        }

        return 1;
    }

    private double calculateFee(int hours) {
        return hours * DatabaseHelper.HOURLY_RATE;
    }

    private void updateFee() {

        int hours = getSelectedHours();
        double fee = calculateFee(hours);

        tvFee.setText(
                String.format(Locale.getDefault(), "RM %.2f", fee)
        );
    }

    private String getSelectedPaymentMethod() {

        int selectedId = rgPayment.getCheckedRadioButtonId();

        if (selectedId == -1) {
            return "";
        }

        RadioButton selectedButton = findViewById(selectedId);

        return selectedButton.getText().toString();
    }

    private void onConfirmClicked() {


        if (permit != null) {
            confirmWithPermit();
            return;
        }


        String plate = etPlate.getText().toString().trim();

        if (plate.isEmpty()) {
            etPlate.setError("Please enter your plate number");
            etPlate.requestFocus();
            return;
        }

        int hours = getSelectedHours();

        double fee = calculateFee(hours);

        String method = getSelectedPaymentMethod();

        if (method.isEmpty()) {
            showError("Please select a payment method.");
            return;
        }

        showPaymentConfirmation(plate, hours, fee, method);
    }

    private void confirmWithPermit() {

        boolean reserved = db.reserveSpace(lotId);

        if (!reserved) {
            showError("Sorry, this parking lot is full.");
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Parking Confirmation")
                .setMessage(
                        "Your parking has been confirmed!\n\n"
                                + "Parking lot: " + lot.name + "\n"
                                + "Vehicle plate: " + permit.plate + "\n"
                                + "Semester: " + permit.semester + "\n\n"
                                + "Your parking permit is active.\n"
                                + "No additional payment is required."
                )
                .setPositiveButton("OK",
                        (dialog, which) -> returnToMenu())
                .setCancelable(false)
                .show();
    }

    private void showPaymentConfirmation(
            String plate,
            int hours,
            double fee,
            String method) {

        String message =
                "Parking lot: " + lot.name + "\n"
                        + "Vehicle plate: " + plate + "\n"
                        + "Duration: " + hours + " hour(s)\n"
                        + "Payment method: " + method + "\n\n"
                        + "Total amount: RM "
                        + String.format(Locale.getDefault(), "%.2f", fee)
                        + "\n\n"
                        + "Do you want to proceed with the payment?";

        new AlertDialog.Builder(this)
                .setTitle("Confirm Payment")
                .setMessage(message)

                .setPositiveButton("Proceed to Pay",
                        (dialog, which) ->
                                proceedToPay(plate, hours, fee, method))

                .setNegativeButton("Return to Menu",
                        (dialog, which) -> returnToMenu())

                .show();
    }

    private void proceedToPay(
            String plate,
            int hours,
            double fee,
            String method) {

        boolean reserved = db.reserveSpace(lotId);

        if (!reserved) {
            showError("Sorry, this parking lot is full.");
            return;
        }

        long paymentId = db.insertPayment(
                userId,
                lotId,
                plate,
                hours,
                fee,
                method
        );

        if (paymentId == -1) {
            showError(
                    "Payment record could not be saved. "
                            + "Please try again."
            );
            return;
        }

        showPaymentSuccess(plate, hours, fee);
    }

    private void showPaymentSuccess(
            String plate,
            int hours,
            double fee) {

        String message =
                "Your parking payment was successful!\n\n"
                        + "Parking lot: " + lot.name + "\n"
                        + "Vehicle plate: " + plate + "\n"
                        + "Duration: " + hours + " hour(s)\n"
                        + "Amount paid: RM "
                        + String.format(Locale.getDefault(), "%.2f", fee);

        new AlertDialog.Builder(this)
                .setTitle("Payment Successful")
                .setMessage(message)

                .setPositiveButton("Return to Menu",
                        (dialog, which) -> returnToMenu())

                .setCancelable(false)
                .show();
    }

    private void returnToMenu() {

        Intent intent = new Intent(
                ParkingPaymentActivity.this,
                MainActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
        );

        startActivity(intent);

        finish();
    }

    private void showError(String message) {

        new AlertDialog.Builder(this)
                .setTitle("Notice")
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    private void showErrorAndReturn(String message) {

        new AlertDialog.Builder(this)
                .setTitle("Error")
                .setMessage(message)
                .setPositiveButton("OK",
                        (dialog, which) -> returnToMenu())
                .setCancelable(false)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (db != null) {
            db.close();
        }
    }
}
