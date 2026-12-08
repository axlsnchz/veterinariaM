package mx.edu.utez.veterinariaM.service;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Gráfica de ventas por día en SVG inline para Thymeleaf (sin librerías ni JSON). */
@Getter
public class GraficaVentas {
    public static final int ANCHO = 680;
    public static final int ALTO = 240;
    private static final int IZQ = 64, DER = 20, ARRIBA = 20, ABAJO = 40;
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM");

    @Getter
    @AllArgsConstructor
    public static class Barra {
        private final String x;
        private final String y;
        private final String ancho;
        private final String alto;
        private final String fecha;
        private final String monto;
    }

    @Getter
    @AllArgsConstructor
    public static class Marca {
        private final String y;
        private final String texto;
    }

    private final List<Barra> barras = new ArrayList<>();
    private final List<Marca> marcasY = new ArrayList<>();
    private String ejeX = "";
    private String ejeY = "";
    private String fechaInicio = "";
    private String fechaFin = "";
    private String descripcion = "";

    public static GraficaVentas desde(Map<LocalDate, BigDecimal> porDia) {
        GraficaVentas g = new GraficaVentas();
        if (porDia.isEmpty()) return g;

        double max = 0;
        for (BigDecimal v : porDia.values()) {
            if (v.doubleValue() > max) max = v.doubleValue();
        }
        if (max <= 0) max = 100;
        double yMax = max * 1.1;
        double anchoUtil = ANCHO - IZQ - DER;
        double altoUtil = ALTO - ARRIBA - ABAJO;
        int n = porDia.size();
        double paso = anchoUtil / n;
        double anchoBarra = Math.max(4, Math.min(36, paso * 0.7));

        int i = 0;
        LocalDate primera = null, ultima = null;
        for (Map.Entry<LocalDate, BigDecimal> e : porDia.entrySet()) {
            if (primera == null) primera = e.getKey();
            ultima = e.getKey();
            double val = e.getValue().doubleValue();
            double h = (val / yMax) * altoUtil;
            double x = IZQ + i * paso + (paso - anchoBarra) / 2.0;
            double y = ARRIBA + altoUtil - h;
            g.barras.add(new Barra(num(x), num(y), num(anchoBarra), num(h),
                    e.getKey().format(FECHA), e.getValue().toPlainString()));
            i++;
        }
        for (int m = 0; m <= 3; m++) {
            double valor = yMax * m / 3.0;
            double y = ARRIBA + altoUtil * (1 - (double) m / 3.0);
            g.marcasY.add(new Marca(num(y), "$" + String.format(Locale.ROOT, "%.0f", valor)));
        }
        g.ejeX = num(IZQ) + "," + num(ALTO - ABAJO) + " " + num(ANCHO - DER) + "," + num(ALTO - ABAJO);
        g.ejeY = num(IZQ) + "," + num(ARRIBA) + " " + num(IZQ) + "," + num(ALTO - ABAJO);
        g.fechaInicio = primera.format(FECHA);
        g.fechaFin = ultima.format(FECHA);
        g.descripcion = "Ventas diarias del " + g.fechaInicio + " al " + g.fechaFin + " (" + n + (n == 1 ? " día)." : " días).");
        return g;
    }

    public boolean isVacia() {
        return barras.isEmpty();
    }

    public int getAncho() {
        return ANCHO;
    }

    public int getAlto() {
        return ALTO;
    }

    private static String num(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }
}
