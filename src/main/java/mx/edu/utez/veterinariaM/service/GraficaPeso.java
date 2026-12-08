package mx.edu.utez.veterinariaM.service;

import lombok.AllArgsConstructor;
import lombok.Getter;
import mx.edu.utez.veterinariaM.repository.ConsultaRepository.PesoRegistro;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Datos ya calculados para dibujar la gráfica de peso como SVG con Thymeleaf (sin librerías ni JSON).
 * Las coordenadas se guardan como texto con punto decimal para que no dependan del idioma del servidor.
 */
@Getter
public class GraficaPeso {
    public static final int ANCHO = 640;
    public static final int ALTO = 260;
    private static final int IZQ = 56, DER = 24, ARRIBA = 20, ABAJO = 44;
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Getter
    @AllArgsConstructor
    public static class Punto {
        private final String x;
        private final String y;
        private final String fecha;
        private final String peso;
    }

    @Getter
    @AllArgsConstructor
    public static class Marca {
        private final String y;
        private final String texto;
    }

    private final List<Punto> puntos = new ArrayList<>();
    private final List<Marca> marcasY = new ArrayList<>();
    private String polilinea = "";
    private String ejeX = "";
    private String ejeYBase = "";
    private String descripcion = "";

    /** Los pesos se reciben del más reciente al más antiguo; la gráfica va de izquierda (antiguo) a derecha (reciente). */
    public static GraficaPeso desde(List<PesoRegistro> registros) {
        GraficaPeso g = new GraficaPeso();
        if (registros.isEmpty()) return g;
        List<PesoRegistro> orden = new ArrayList<>(registros);
        orden.sort(Comparator.comparing(PesoRegistro::getFecha));

        BigDecimal min = orden.get(0).getPeso(), max = min;
        for (PesoRegistro r : orden) {
            if (r.getPeso().compareTo(min) < 0) min = r.getPeso();
            if (r.getPeso().compareTo(max) > 0) max = r.getPeso();
        }
        double lo = min.doubleValue(), hi = max.doubleValue();
        double relleno = Math.max((hi - lo) * 0.15, 0.5);
        double yMin = Math.max(0, lo - relleno), yMax = hi + relleno;
        double anchoUtil = ANCHO - IZQ - DER, altoUtil = ALTO - ARRIBA - ABAJO;

        long t0 = orden.get(0).getFecha().toEpochSecond(ZoneOffset.UTC);
        long t1 = orden.get(orden.size() - 1).getFecha().toEpochSecond(ZoneOffset.UTC);
        StringBuilder linea = new StringBuilder();
        for (PesoRegistro r : orden) {
            double fx = (t1 == t0) ? 0.5 : (double) (r.getFecha().toEpochSecond(ZoneOffset.UTC) - t0) / (t1 - t0);
            double x = IZQ + fx * anchoUtil;
            double y = ARRIBA + altoUtil * (1 - (r.getPeso().doubleValue() - yMin) / (yMax - yMin));
            g.puntos.add(new Punto(n(x), n(y), r.getFecha().format(FECHA), r.getPeso().stripTrailingZeros().toPlainString()));
            if (linea.length() > 0) linea.append(' ');
            linea.append(n(x)).append(',').append(n(y));
        }
        g.polilinea = linea.toString();
        for (int i = 0; i <= 3; i++) {
            double valor = yMin + (yMax - yMin) * i / 3.0;
            double y = ARRIBA + altoUtil * (1 - (double) i / 3.0);
            g.marcasY.add(new Marca(n(y), String.format(Locale.ROOT, "%.1f", valor)));
        }
        g.ejeX = n(IZQ) + "," + n(ALTO - ABAJO) + " " + n(ANCHO - DER) + "," + n(ALTO - ABAJO);
        g.ejeYBase = n(IZQ) + "," + n(ARRIBA) + " " + n(IZQ) + "," + n(ALTO - ABAJO);
        LocalDateTime primera = orden.get(0).getFecha(), ultima = orden.get(orden.size() - 1).getFecha();
        g.descripcion = "Peso de " + g.puntos.get(0).peso + " kg el " + primera.format(FECHA)
                + (orden.size() > 1 ? " a " + g.puntos.get(orden.size() - 1).peso + " kg el " + ultima.format(FECHA) : "")
                + ", " + orden.size() + (orden.size() == 1 ? " registro." : " registros.");
        return g;
    }

    public boolean isVacia() {
        return puntos.isEmpty();
    }

    public int getAncho() {
        return ANCHO;
    }

    public int getAlto() {
        return ALTO;
    }

    public String getFechaInicio() {
        return puntos.isEmpty() ? "" : puntos.get(0).fecha;
    }

    public String getFechaFin() {
        return puntos.isEmpty() ? "" : puntos.get(puntos.size() - 1).fecha;
    }

    private static String n(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }
}
