package com.example.kolokvijum2bvezba;

import android.Manifest;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationManager;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.kolokvijum2bvezba.database.AppDatabase;
import com.example.kolokvijum2bvezba.database.DrzavaDao;
import com.example.kolokvijum2bvezba.model.Drzava;
import com.example.kolokvijum2bvezba.network.CountriesParser;
import com.example.kolokvijum2bvezba.network.RetrofitClient;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity implements SensorEventListener {

    private static final int REQUEST_LOCATION = 1;
    private static final int REQUEST_AUDIO = 2;

    private TextView textViewLokacija;
    private TextView textViewProximity;
    private Button buttonSnimi;
    private CheckBox checkBoxSnimanje;
    private CheckBox checkBoxDrzave;

    private MediaRecorder mediaRecorder;
    private File snimakFajl;
    private boolean snimanjeUToku = false;
    private boolean drzaveUcitane = false;

    private SensorManager sensorManager;
    private Sensor proximitySensor;

    private DrzavaDao drzavaDao;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        textViewLokacija = findViewById(R.id.textViewLokacija);
        textViewProximity = findViewById(R.id.textViewProximity);
        buttonSnimi = findViewById(R.id.buttonSnimi);
        checkBoxSnimanje = findViewById(R.id.checkBoxSnimanje);
        checkBoxDrzave = findViewById(R.id.checkBoxDrzave);

        drzavaDao = AppDatabase.getInstance(this).drzavaDao();

        prikaziLokaciju();
        podesiProximity();
        podesiSnimanje();
        podesiDrzave();
    }

    private void prikaziLokaciju() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    REQUEST_LOCATION);
            return;
        }

        LocationManager locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        Location location = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);

        if (location == null) {
            location = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
        }

        if (location != null) {
            double sirina = location.getLatitude();
            double duzina = location.getLongitude();
            textViewLokacija.setText("Širina: " + sirina + "\nDužina: " + duzina);
        } else {
            textViewLokacija.setText("Lokacija nije dostupna");
        }
    }

    private void podesiProximity() {
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        proximitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY);

        if (proximitySensor == null) {
            textViewProximity.setText("Proximity senzor nije dostupan");
        } else {
            textViewProximity.setText("Proximity: pokrij senzor iznad ekrana\n(max: "
                    + proximitySensor.getMaximumRange() + " cm)");
        }
    }

    private void podesiSnimanje() {
        buttonSnimi.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.RECORD_AUDIO},
                        REQUEST_AUDIO);
                return;
            }
            pokreniSnimanje();
        });

        checkBoxSnimanje.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                zaustaviSnimanje();
            }
        });
    }

    private void pokreniSnimanje() {
        if (snimanjeUToku) {
            return;
        }

        try {
            snimakFajl = new File(getFilesDir(), "snimak.3gp");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                mediaRecorder = new MediaRecorder(this);
            } else {
                mediaRecorder = new MediaRecorder();
            }
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
            mediaRecorder.setOutputFile(snimakFajl.getAbsolutePath());
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
            mediaRecorder.prepare();
            mediaRecorder.start();

            snimanjeUToku = true;
            buttonSnimi.setEnabled(false);
            checkBoxSnimanje.setChecked(false);
            Toast.makeText(this, "Snimanje pokrenuto", Toast.LENGTH_SHORT).show();
        } catch (IOException e) {
            Toast.makeText(this, "Greška pri snimanju", Toast.LENGTH_SHORT).show();
            oslobodiRecorder();
        }
    }

    private void zaustaviSnimanje() {
        if (!snimanjeUToku || mediaRecorder == null) {
            return;
        }

        try {
            mediaRecorder.stop();
            long velicina = snimakFajl != null ? snimakFajl.length() : 0;
            Toast.makeText(this,
                    "Snimak sačuvan (" + velicina + " B)\n" + snimakFajl.getAbsolutePath(),
                    Toast.LENGTH_LONG).show();
        } catch (RuntimeException e) {
            Toast.makeText(this, "Greška pri zaustavljanju snimanja", Toast.LENGTH_SHORT).show();
        } finally {
            oslobodiRecorder();
            snimanjeUToku = false;
            buttonSnimi.setEnabled(true);
        }
    }

    private void oslobodiRecorder() {
        if (mediaRecorder != null) {
            mediaRecorder.release();
            mediaRecorder = null;
        }
    }

    private void podesiDrzave() {
        checkBoxDrzave.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isChecked) {
                return;
            }

            if (!drzaveUcitane) {
                ucitajDrzave();
            } else {
                obrisiPoslednjuDrzavu();
            }
        });
    }

    private void ucitajDrzave() {
        RetrofitClient.getApiService().getCountries().enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(@NonNull Call<ResponseBody> call,
                                   @NonNull Response<ResponseBody> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    Toast.makeText(MainActivity.this, "Greška pri dobavljanju država",
                            Toast.LENGTH_SHORT).show();
                    checkBoxDrzave.setChecked(false);
                    return;
                }

                try {
                    String rawJson = response.body().string();
                    List<Drzava> drzave = CountriesParser.parse(rawJson);

                    executor.execute(() -> {
                        drzavaDao.deleteAll();
                        drzavaDao.insertAll(drzave);
                        int broj = drzavaDao.getCount();
                        Drzava prva = drzavaDao.getFirst();
                        Drzava poslednja = drzavaDao.getLast();
                        drzaveUcitane = true;

                        runOnUiThread(() -> {
                            String primer = prva.getName() + " (" + prva.getCode() + ")";
                            String poslednjaInfo = poslednja.getName() + " (" + poslednja.getCode() + ")";
                            Toast.makeText(MainActivity.this,
                                    "Sačuvano: " + broj + " država\nPrva: " + primer
                                            + "\nPoslednja: " + poslednjaInfo,
                                    Toast.LENGTH_LONG).show();
                        });
                    });
                } catch (IOException e) {
                    Toast.makeText(MainActivity.this,
                            "Greška pri čitanju odgovora",
                            Toast.LENGTH_SHORT).show();
                    checkBoxDrzave.setChecked(false);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this,
                            "Greška pri parsiranju: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                    checkBoxDrzave.setChecked(false);
                }
            }

            @Override
            public void onFailure(@NonNull Call<ResponseBody> call, @NonNull Throwable t) {
                Toast.makeText(MainActivity.this,
                        "Mrežna greška: " + t.getMessage(),
                        Toast.LENGTH_SHORT).show();
                checkBoxDrzave.setChecked(false);
            }
        });
    }

    private void obrisiPoslednjuDrzavu() {
        executor.execute(() -> {
            Drzava poslednja = drzavaDao.getLast();
            String obrisana = poslednja != null
                    ? poslednja.getName() + " (" + poslednja.getCode() + ")"
                    : "nema";
            if (poslednja != null) {
                drzavaDao.deleteById(poslednja.getId());
            }
            int preostalo = drzavaDao.getCount();
            Drzava novaPoslednja = drzavaDao.getLast();
            String novaPoslednjaInfo = novaPoslednja != null
                    ? novaPoslednja.getName() + " (" + novaPoslednja.getCode() + ")"
                    : "nema";

            runOnUiThread(() ->
                    Toast.makeText(MainActivity.this,
                            "Obrisano: " + obrisana + "\nPreostalo: " + preostalo
                                    + "\nNova poslednja: " + novaPoslednjaInfo,
                            Toast.LENGTH_LONG).show());
        });
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_PROXIMITY) {
            float vrednost = event.values[0];
            float max = proximitySensor.getMaximumRange();
            boolean blizu = vrednost < max;
            String stanje = blizu ? "BLIZU (pokriven)" : "DALEKO (otkriven)";
            textViewProximity.setText("Proximity: " + vrednost + " cm\n" + stanje
                    + "\n(max: " + max + " cm, pokrij senzor iznad ekrana)");
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (proximitySensor != null) {
            sensorManager.registerListener(this, proximitySensor, SensorManager.SENSOR_DELAY_FASTEST);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensorManager.unregisterListener(this);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        oslobodiRecorder();
        executor.shutdown();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (grantResults.length == 0 || grantResults[0] != PackageManager.PERMISSION_GRANTED) {
            if (requestCode == REQUEST_LOCATION) {
                textViewLokacija.setText("Dozvola za lokaciju nije data");
            } else if (requestCode == REQUEST_AUDIO) {
                Toast.makeText(this, "Dozvola za mikrofon nije data", Toast.LENGTH_SHORT).show();
            }
            return;
        }

        if (requestCode == REQUEST_LOCATION) {
            prikaziLokaciju();
        } else if (requestCode == REQUEST_AUDIO) {
            pokreniSnimanje();
        }
    }
}
