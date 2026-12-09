package com.example.smartpark;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;
import org.maplibre.android.MapLibre;
import org.maplibre.android.WellKnownTileServer;
import org.maplibre.android.annotations.MarkerOptions;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MAP_DEBUG";

    private static final String MAP_STYLE =
            "https://tiles.openfreemap.org/styles/liberty";

    private static final String WEATHER_URL =
            "https://api.open-meteo.com/v1/forecast"
                    + "?latitude=4.34&longitude=101.14"
                    + "&current=temperature_2m,precipitation";

    private MapView mapView;
    private MapLibreMap maplibreMap;
    private boolean styleReady = false;
    private boolean cameraMoved = false;

    private DatabaseHelper db;
    private SessionManager session;

    private AutoCompleteTextView actvDestination;
    private TextView tvWeather;


    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        session = new SessionManager(this);

        if (!session.isLoggedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        MapLibre.getInstance(
                getApplicationContext(),
                null,
                WellKnownTileServer.MapLibre
        );

        setContentView(R.layout.activity_main);

        db = new DatabaseHelper(this);

        mapView = findViewById(R.id.mapView);
        actvDestination = findViewById(R.id.actvDestination);
        tvWeather = findViewById(R.id.tvWeather);

        TextView tvGreeting = findViewById(R.id.tvGreeting);
        TextView btnLogout = findViewById(R.id.btnLogout);
        TextView btnFind = findViewById(R.id.btnFind);
        TextView btnEvent = findViewById(R.id.btnEvent);
        TextView btnReport = findViewById(R.id.btnReport);
        TextView btnPermit = findViewById(R.id.btnPermit);

        tvGreeting.setText("Hi, " + session.getUserName());

        setupDestinationSearch();

        btnFind.setOnClickListener(v -> onFindParkingClicked());

        btnEvent.setOnClickListener(v ->
                startActivity(new Intent(this, EventParkingActivity.class)));

        btnReport.setOnClickListener(v ->
                startActivity(new Intent(this, IssueReportActivity.class)));

        btnPermit.setOnClickListener(v ->
                startActivity(new Intent(this, PermitPaymentActivity.class)));

        btnLogout.setOnClickListener(v -> logout());

        loadWeather();

        mapView.onCreate(savedInstanceState);

        mapView.addOnDidFailLoadingMapListener(errorMessage -> {
            Log.e(TAG, "MAP LOADING FAILED: " + errorMessage);
        });

        mapView.getMapAsync(map -> {

            Log.d(TAG, "MAP VIEW READY");

            maplibreMap = map;

            map.setStyle(MAP_STYLE, style -> {

                Log.d(TAG, "MAP STYLE LOADED");

                map.getUiSettings().setScrollGesturesEnabled(false);

                map.getUiSettings().setZoomGesturesEnabled(false);

                map.getUiSettings().setRotateGesturesEnabled(false);

                map.getUiSettings().setTiltGesturesEnabled(false);

                map.setOnMarkerClickListener(marker -> {

                    for (DatabaseHelper.ParkingLot lot : db.getAllLots()) {

                        if (lot.name.equals(marker.getTitle())) {

                            showParkingDetails(lot);

                            break;
                        }
                    }

                    return true;
                });

                styleReady = true;

                showParkingMarkers();
            });
        });
    }


    private void setupDestinationSearch() {

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_dropdown_item_1line,
                db.getDestinationNames());

        actvDestination.setAdapter(adapter);

        actvDestination.setOnClickListener(v -> actvDestination.showDropDown());
    }

    private void onFindParkingClicked() {

        String name = actvDestination.getText().toString().trim();

        if (name.isEmpty()) {
            actvDestination.setError("Please choose where you are going");
            actvDestination.requestFocus();
            return;
        }

        DatabaseHelper.Destination destination = db.getDestination(name);

        if (destination == null) {
            actvDestination.setError("Please choose a destination from the list");
            actvDestination.showDropDown();
            return;
        }

        Intent intent = new Intent(this, RecommendationActivity.class);
        intent.putExtra(RecommendationActivity.EXTRA_DESTINATION, destination.name);
        startActivity(intent);
    }

    private void logout() {

        session.logout();

        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }


    private void loadWeather() {

        tvWeather.setText("Weather: loading...");

        new Thread(() -> {

            String result;

            try {

                URL url = new URL(WEATHER_URL);

                HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);

                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(connection.getInputStream()));

                StringBuilder json = new StringBuilder();
                String line;

                while ((line = reader.readLine()) != null) {
                    json.append(line);
                }

                reader.close();
                connection.disconnect();

                JSONObject current = new JSONObject(json.toString())
                        .getJSONObject("current");

                double temperature = current.getDouble("temperature_2m");
                double rain = current.getDouble("precipitation");

                result = String.format(Locale.US, "Weather: %.0f\u00B0C, %s",
                        temperature, rain > 0 ? "raining now" : "no rain now");

            } catch (Exception e) {

                Log.e(TAG, "WEATHER FAILED: " + e.getMessage());

                result = "Weather: not available";
            }

            final String text = result;

            runOnUiThread(() -> tvWeather.setText(text));

        }).start();
    }

    private void showParkingMarkers() {

        if (maplibreMap == null || !styleReady) {
            return;
        }

        maplibreMap.clear();

        List<DatabaseHelper.ParkingLot> parkingList = db.getAllLots();

        if (parkingList.isEmpty()) {
            return;
        }

        LatLngBounds.Builder boundsBuilder = new LatLngBounds.Builder();

        for (DatabaseHelper.ParkingLot lot : parkingList) {

            LatLng position = new LatLng(lot.latitude, lot.longitude);

            maplibreMap.addMarker(new MarkerOptions()
                    .position(position)
                    .title(lot.name)
                    .snippet(lot.freeSpaces + " of " + lot.totalSpaces + " spaces free")
            );

            boundsBuilder.include(position);
        }

        if (cameraMoved) {
            return;
        }

        cameraMoved = true;

        LatLngBounds bounds = boundsBuilder.build();

        mapView.post(() -> {

            int padding = (int) (50 *
                    getResources().getDisplayMetrics().density);

            if (parkingList.size() == 1) {

                DatabaseHelper.ParkingLot only = parkingList.get(0);

                maplibreMap.setCameraPosition(
                        new CameraPosition.Builder()
                                .target(new LatLng(only.latitude, only.longitude))
                                .zoom(15)
                                .build()
                );

            } else {

                maplibreMap.animateCamera(
                        CameraUpdateFactory.newLatLngBounds(bounds, padding),
                        500
                );
            }
        });
    }

    private void showParkingDetails(DatabaseHelper.ParkingLot lot) {

        LinearLayout layout = new LinearLayout(this);

        layout.setOrientation(LinearLayout.VERTICAL);

        int padding = (int) (16 *
                getResources().getDisplayMetrics().density);

        layout.setPadding(padding, padding, padding, padding);

        ImageView imageView = new ImageView(this);

        showParkingImage(lot,imageView);

        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);

        layout.addView(imageView,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        (int) (180 *
                                getResources().getDisplayMetrics().density)
                )
        );

        TextView tvName = new TextView(this);

        tvName.setText(lot.name);

        tvName.setTextSize(20);

        tvName.setTextColor(Color.BLACK);

        tvName.setPadding(0, padding, 0, 8);

        layout.addView(tvName);

        TextView tvDescription = new TextView(this);

        tvDescription.setText(lot.description + "\n" + lot.freeSpaces
                + " of " + lot.totalSpaces + " spaces free");

        tvDescription.setTextSize(15);

        tvDescription.setTextColor(Color.DKGRAY);

        layout.addView(tvDescription);

        new AlertDialog.Builder(this)
                .setView(layout)
                .setPositiveButton("Close", null)
                .show();
    }

    private void showParkingImage(DatabaseHelper.ParkingLot parking, ImageView imageView) {

        String imageName = parking.name
                .toLowerCase()
                .replace(" ", "_");

        int imageId = getResources().getIdentifier(
                imageName,
                "drawable",
                getPackageName()
        );

        if (imageId != 0) {
            imageView.setImageResource(imageId);
        }
    }

    @Override
    protected void onStart() {

        super.onStart();

        if (mapView != null) {
            mapView.onStart();
        }
    }

    @Override
    protected void onResume() {

        super.onResume();

        if (mapView != null) {
            mapView.onResume();
        }
        showParkingMarkers();
    }

    @Override
    protected void onPause() {

        if (mapView != null) {
            mapView.onPause();
        }

        super.onPause();
    }

    @Override
    protected void onStop() {

        if (mapView != null) {
            mapView.onStop();
        }

        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {

        super.onSaveInstanceState(outState);

        if (mapView != null) {
            mapView.onSaveInstanceState(outState);
        }
    }

    @Override
    protected void onDestroy() {

        if (mapView != null) {
            mapView.onDestroy();
        }

        if (db != null) {
            db.close();
        }

        super.onDestroy();
    }

    @Override
    public void onLowMemory() {

        super.onLowMemory();

        if (mapView != null) {
            mapView.onLowMemory();
        }
    }
}