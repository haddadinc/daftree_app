package com.hpp.daftree.ui;

import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.hpp.daftree.R;
import com.hpp.daftree.models.LocalWebServer;

import java.io.IOException;
import java.util.Locale;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import java.io.IOException;
import java.util.Locale;

public class WebServerActivity extends AppCompatActivity {

    private LocalWebServer server;
    private TextView tvStatus, tvIpAddress;
    private Button btnStartStop;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_web_server);

        tvStatus = findViewById(R.id.tv_status);
        tvIpAddress = findViewById(R.id.tv_ip_address);
        btnStartStop = findViewById(R.id.btn_start_stop);
        Toolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        btnStartStop.setOnClickListener(v -> {
            if (server != null && server.isAlive()) {
                stopServer();
            } else {
                startServer();
            }
        });
    }

    private void startServer() {
        try {
            server = new LocalWebServer(8080, this);
            server.start();
            tvStatus.setText("الخادم يعمل");
            btnStartStop.setText("إيقاف الخادم");
            tvIpAddress.setText(String.format(Locale.US, "http://%s:8080", getIpAddress()));
        } catch (IOException e) {
            e.printStackTrace();
            tvStatus.setText("خطأ في تشغيل الخادم");
        }
    }

    private void stopServer() {
        if (server != null) {
            server.stop();
            server = null;
        }
        tvStatus.setText("الخادم متوقف");
        btnStartStop.setText("بدء الخادم");
        tvIpAddress.setText("");
    }

    private String getIpAddress() {
        WifiManager wifiManager = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        int ipAddress = wifiManager.getConnectionInfo().getIpAddress();
        return String.format(Locale.US, "%d.%d.%d.%d",
                (ipAddress & 0xff),
                (ipAddress >> 8 & 0xff),
                (ipAddress >> 16 & 0xff),
                (ipAddress >> 24 & 0xff));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopServer();
    }
}