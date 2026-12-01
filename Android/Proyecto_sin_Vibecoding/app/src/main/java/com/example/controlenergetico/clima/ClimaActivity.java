package com.example.controlenergetico.clima;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.controlenergetico.R;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.Task;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ClimaActivity extends AppCompatActivity {
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private FusedLocationProviderClient fusedLocationClient;
    private ActivityResultLauncher<String[]> permisosLauncher;
    TextView tvClima;
    TextView tvTemperatura;
    TextView tvHumedad;
    TextView tvViento;
    TextView tvHorario;
    Button btnActualizar;
    TextView tvStatus;

    // claves de SharedPreferences
    private static final String PREFS_CLIMA = "clima_prefs";
    private static final String KEY_CLIMA = "clima";
    private static final String KEY_TEMPERATURA = "temperatura";
    private static final String KEY_HUMEDAD = "humedad";
    private static final String KEY_VIENTO = "viento";
    private static final String KEY_HORARIO = "horario";
    private static final String KEY_COORDENADAS = "coordenadas";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_clima);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        btnActualizar = findViewById(R.id.btnActualizar);
        btnActualizar.setOnClickListener(v -> consultarClima());
        tvClima = findViewById(R.id.tvClima);
        tvTemperatura = findViewById(R.id.tvTemperatura);
        tvHumedad = findViewById(R.id.tvHumedad);
        tvViento = findViewById(R.id.tvViento);
        tvHorario = findViewById(R.id.tvHorario);
        tvStatus = findViewById(R.id.tvStatus);

        cargarUltimaMedicion();

        permisosLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                result -> {
                    Boolean fine = result.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                    Boolean coarse = result.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false);
                    if (Boolean.TRUE.equals(fine) || Boolean.TRUE.equals(coarse)) {
                        obtenerCoordenadas();
                    } else {
                        tvStatus.setText("Permiso de ubicacion no concedido.");
                        restaurarBotonActualizar();
                    }
                });

        // Utilidad de google play, crea y devuelve el cliente.
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executorService.shutdownNow();
        handler.removeCallbacksAndMessages(null);
    }

    private void consultarClima() {
        btnActualizar.setEnabled(false);
        btnActualizar.setText("Actualizando...");
        // Verifica permiso, si no lo tiene le pide al usuario
        boolean hasFine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        boolean hasCoarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        if (hasFine || hasCoarse) {
            obtenerCoordenadas();
        } else {
            tvStatus.setText("Solicitando permisos...");
            permisosLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private void obtenerCoordenadas() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            restaurarBotonActualizar();
            return;
        }
        tvStatus.setText("Obteniendo coordenadas...");

        Task<Location> res = fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY, null
        ).addOnSuccessListener(this, location -> {
            if (location != null) {
                obtenerClima(location);
            } else {
                // Intento ultima ubicacion
                fusedLocationClient.getLastLocation().addOnSuccessListener(this, ultUbicacion -> {
                    if (ultUbicacion != null) {
                        obtenerClima(ultUbicacion);
                    } else {
                        tvStatus.setText("No se pudo obtener las coordenadas. Intente de nuevo.");
                        restaurarBotonActualizar();
                    }
                });
            }
        }).addOnFailureListener(this, e -> {
            tvStatus.setText("No se pudo obtener las coordenadas. Intente de nuevo.");
            restaurarBotonActualizar();
        });
    }

    private void obtenerClima(Location location) {
        double lat = location.getLatitude();
        double lon = location.getLongitude();
        if (!executorService.isShutdown()) {
            executorService.execute(() -> conectarApiClima(lat, lon));
        }
    }

    private void conectarApiClima(double lat, double lon) {
        HttpURLConnection conexion = null;
        try {
            String urlStr = String.format(
                    Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.6f&longitude=%.6f&current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code&timezone=auto",
                    lat, lon
            );
            URL url = new URL(urlStr);
            conexion = (HttpURLConnection) url.openConnection();
            conexion.setRequestMethod("GET");
            conexion.setConnectTimeout(8000);
            conexion.setReadTimeout(8000);

            int codigo = conexion.getResponseCode();
            if (codigo != HttpURLConnection.HTTP_OK) {
                throw new Exception("HTTP " + codigo);
            }

            BufferedReader reader = new BufferedReader(new InputStreamReader(conexion.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            reader.close();

            JSONObject root = new JSONObject(sb.toString());
            DatosClima datosClima = DatosClima.parsearDatos(root);

            guardarUltimaMedicion(datosClima);

            handler.post(() -> {
                if (isFinishing() || isDestroyed())
                    return;
                if (tvClima != null) tvClima.setText(datosClima.getClima());
                if (tvTemperatura != null) tvTemperatura.setText(datosClima.getTemperatura());
                if (tvHumedad != null) tvHumedad.setText(datosClima.getHumedad());
                if (tvViento != null) tvViento.setText(datosClima.getViento());
                if (tvHorario != null) tvHorario.setText(datosClima.getHorario());
                if (tvStatus != null) tvStatus.setText("Coordenadas: " + datosClima.getCoordenadas());
                restaurarBotonActualizar();
            });

        } catch (Exception e) {
            handler.post(() -> {
                if (isFinishing() || isDestroyed())
                    return;
                if (tvStatus != null) {
                    tvStatus.setText("No se pudo conectar al servicio de Clima. Intente de nuevo.");
                }
                restaurarBotonActualizar();
            });
        } finally {
            if (conexion != null) {
                conexion.disconnect();
            }
        }
    }

    private void restaurarBotonActualizar() {
        handler.post(() -> {
            if (isFinishing() || isDestroyed())
                return;
            if (btnActualizar != null) {
                btnActualizar.setEnabled(true);
                btnActualizar.setText("Actualizar");
            }
        });
    }

    private void guardarUltimaMedicion(DatosClima datos) {
        getSharedPreferences(PREFS_CLIMA, MODE_PRIVATE)
                .edit()
                .putString(KEY_CLIMA, datos.getClima())
                .putString(KEY_TEMPERATURA, datos.getTemperatura())
                .putString(KEY_HUMEDAD, datos.getHumedad())
                .putString(KEY_VIENTO, datos.getViento())
                .putString(KEY_HORARIO, datos.getHorario())
                .putString(KEY_COORDENADAS, datos.getCoordenadas())
                .apply();
    }

    private void cargarUltimaMedicion() {
        android.content.SharedPreferences prefs = getSharedPreferences(PREFS_CLIMA, MODE_PRIVATE);
        String temp = prefs.getString(KEY_TEMPERATURA, null);
        if (temp == null) {
            return;
        }

        if (tvClima != null) tvClima.setText(prefs.getString(KEY_CLIMA, ""));
        if (tvTemperatura != null) tvTemperatura.setText(temp);
        if (tvHumedad != null) tvHumedad.setText(prefs.getString(KEY_HUMEDAD, ""));
        if (tvViento != null) tvViento.setText(prefs.getString(KEY_VIENTO, ""));
        if (tvHorario != null) tvHorario.setText(prefs.getString(KEY_HORARIO, ""));

        String coords = prefs.getString(KEY_COORDENADAS, null);
        if (tvStatus != null && coords != null) {
            tvStatus.setText("Coordenadas: " + coords);
        }
    }
}