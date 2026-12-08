package com.example.smartpark;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.maplibre.android.MapLibre;
import org.maplibre.android.WellKnownTileServer;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MapLibre.getInstance(
                getApplicationContext(),
                null,
                WellKnownTileServer.MapLibre
        );
        setContentView(R.layout.activity_main);
        TextView btnFind = findViewById(R.id.btnFind);
        TextView btnEvent = findViewById(R.id.btnEvent);
        TextView btnReport = findViewById(R.id.btnReport);
        TextView btnPermit = findViewById(R.id.btnPermit);

        btnFind.setOnClickListener(v -> {

            Intent intent = new Intent(this, RecommendationActivity.class);
            startActivity(intent);
        });

        btnEvent.setOnClickListener(v -> {
            startActivity(new Intent(this, EventParkingActivity.class));
        });

        btnReport.setOnClickListener(v -> {
            startActivity(new Intent(this, IssueReportActivity.class));
        });

        btnPermit.setOnClickListener(v -> {
            startActivity(new Intent(this, PermitPaymentActivity.class));
        });
    }
}