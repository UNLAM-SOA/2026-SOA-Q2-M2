package com.example.controlenergetico.clima;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

public class DatosClima {
    private String clima;
    private String temperatura;
    private String humedad;
    private String viento;
    private String horario;
    private String coordenadas;

    public DatosClima() {}
    DatosClima(String clima, String temperatura, String humedad,
               String viento, String horario, String coordenadas) {
        this.clima = clima;
        this.temperatura = temperatura;
        this.humedad = humedad;
        this.viento = viento;
        this.horario = horario;
        this.coordenadas = coordenadas;
    }

    public static DatosClima parsearDatos(JSONObject root) throws JSONException {
        JSONObject current = root.getJSONObject("current");
        double temp = current.getDouble("temperature_2m");
        int humidity = current.getInt("relative_humidity_2m");
        double wind = current.getDouble("wind_speed_10m");
        int weatherCode = current.getInt("weather_code");

        double lat = root.optDouble("latitude", Double.NaN);
        double lon = root.optDouble("longitude", Double.NaN);

        String coorFormateado;
        if (!Double.isNaN(lat) && !Double.isNaN(lon)) {
            coorFormateado = String.format(
                    Locale.getDefault(),
                    "%.4f, %.4f",
                    lat, lon
            );
        } else {
            coorFormateado = "--";
        }

        DatosClima datos = new DatosClima();
        datos.clima = traducirWeatherCode(weatherCode);
        datos.temperatura = String.format(Locale.getDefault(), "%.1f °C", temp);
        datos.horario = parsearHorario(current.optString("time", "--"));
        datos.humedad = String.format(Locale.getDefault(), "%d%%", humidity);
        datos.viento = String.format(Locale.getDefault(), "%.1f km/h", wind);
        datos.coordenadas = coorFormateado;

        return datos;
    }

    private static String traducirWeatherCode(int code) {
        if (code == 0) return "Despejado";
        if (code == 1 || code == 2 || code == 3) return "Parcialmente nublado / Nublado";
        if (code == 45 || code == 48) return "Niebla";
        if (code >= 51 && code <= 67) return "Llovizna / Lluvia";
        if (code >= 71 && code <= 77) return "Nieve";
        if (code >= 80 && code <= 82) return "Chaparrones";
        if (code >= 95) return "Tormenta";
        return "Codigo " + code;
    }

    private static String parsearHorario (String time){
        if (time == null || time.isEmpty()) {
            return "Horario:  --";
        }
        if (time.contains("T")) {
            String[] partes = time.split("T", 2);
            String fecha = partes[0];
            String hora = partes.length > 1 && !partes[1].isEmpty() ? partes[1] : "--";
            return "Fecha: " + fecha + "  |  Hora: " + hora;
        }
        return time;
    }
    public String getClima() {
        return clima;
    }

    public void setClima(String clima) {
        this.clima = clima;
    }

    public String getTemperatura() {
        return temperatura;
    }

    public void setTemperatura(String temperatura) {
        this.temperatura = temperatura;
    }

    public String getHumedad() {
        return humedad;
    }

    public void setHumedad(String humedad) {
        this.humedad = humedad;
    }

    public String getViento() {
        return viento;
    }

    public void setViento(String viento) {
        this.viento = viento;
    }

    public String getHorario() {
        return horario;
    }

    public void setHorario(String horario) {
        this.horario = horario;
    }

    public String getCoordenadas() {
        return coordenadas;
    }

    public void setCoordenadas(String coordenadas) {
        this.coordenadas = coordenadas;
    }
}
