package mx.edu.utez.veterinariaM.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.*;
import mx.edu.utez.veterinariaM.repository.CitaRepository;
import mx.edu.utez.veterinariaM.repository.TicketRepository;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

/** Módulo 8: Reporte de ventas (PDF/Excel) y Reporte de citas (solo ADMIN). */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ReporteService {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final TicketRepository tickets;
    private final CitaRepository citas;

    @Getter
    @AllArgsConstructor
    public static class FilaConcepto {
        private final String nombre;
        private final int cantidad;
        private final BigDecimal total;
    }

    @Getter
    @AllArgsConstructor
    public static class ReporteVentas {
        private final LocalDate desde;
        private final LocalDate hasta;
        private final int cantidadTickets;
        private final BigDecimal totalVentas;
        private final BigDecimal totalEfectivo;
        private final BigDecimal totalTransferencia;
        private final BigDecimal totalTarjeta;
        private final GraficaVentas grafica;
        private final List<FilaConcepto> topServicios;
        private final List<FilaConcepto> topProductos;
        private final List<FilaConcepto> servicios;
        private final List<FilaConcepto> productos;
    }

    @Getter
    @AllArgsConstructor
    public static class ReporteCitas {
        private final LocalDate desde;
        private final LocalDate hasta;
        private final int totalCitas;
        private final int atendidas;
        private final int canceladas;
        private final int noAsistidas;
        private final int evaluables;
        private final BigDecimal porcentajeInasistencia;
    }

    public void validarRango(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null) throw new ReglaException("Captura ambas fechas del periodo.");
        if (hasta.isBefore(desde)) throw new ReglaException("La fecha final no puede ser anterior a la inicial.");
        if (desde.plusMonths(12).isBefore(hasta)) {
            throw new ReglaException("El rango máximo permitido para reportes es de 12 meses.");
        }
    }

    // ---------- 8.1 Reporte de ventas (excluye tickets cancelados) ----------

    public ReporteVentas reporteVentas(LocalDate desde, LocalDate hasta) {
        validarRango(desde, hasta);
        List<Ticket> pagados = tickets.findByEstadoAndCreadoEnBetweenOrderByCreadoEnDesc(
                EstadoTicket.PAGADO, desde.atStartOfDay(), hasta.atTime(LocalTime.MAX));

        BigDecimal ef = BigDecimal.ZERO, tr = BigDecimal.ZERO, ta = BigDecimal.ZERO, tot = BigDecimal.ZERO;
        Map<LocalDate, BigDecimal> porDia = new TreeMap<>();
        Map<String, int[]> cantServ = new LinkedHashMap<>();
        Map<String, BigDecimal> totServ = new LinkedHashMap<>();
        Map<String, int[]> cantProd = new LinkedHashMap<>();
        Map<String, BigDecimal> totProd = new LinkedHashMap<>();

        for (Ticket t : pagados) {
            tot = tot.add(t.getTotal());
            switch (t.getMetodoPago()) {
                case EFECTIVO -> ef = ef.add(t.getTotal());
                case TRANSFERENCIA -> tr = tr.add(t.getTotal());
                case TARJETA -> ta = ta.add(t.getTotal());
            }
            LocalDate dia = t.getCreadoEn().toLocalDate();
            porDia.merge(dia, t.getTotal(), BigDecimal::add);

            for (TicketRenglon r : t.getRenglones()) {
                if (r.getServicio() != null) {
                    String nom = r.getServicio().getNombre();
                    cantServ.computeIfAbsent(nom, k -> new int[1])[0] += r.getCantidad();
                    totServ.merge(nom, r.getSubtotal(), BigDecimal::add);
                } else if (r.getProducto() != null) {
                    String nom = r.getProducto().getNombre();
                    cantProd.computeIfAbsent(nom, k -> new int[1])[0] += r.getCantidad();
                    totProd.merge(nom, r.getSubtotal(), BigDecimal::add);
                }
            }
        }

        List<FilaConcepto> servicios = ordenarConceptos(cantServ, totServ);
        List<FilaConcepto> productos = ordenarConceptos(cantProd, totProd);
        return new ReporteVentas(
                desde, hasta, pagados.size(),
                tot.setScale(2, RoundingMode.HALF_UP),
                ef.setScale(2, RoundingMode.HALF_UP),
                tr.setScale(2, RoundingMode.HALF_UP),
                ta.setScale(2, RoundingMode.HALF_UP),
                GraficaVentas.desde(porDia),
                servicios.stream().limit(5).toList(),
                productos.stream().limit(5).toList(),
                servicios, productos);
    }

    private static List<FilaConcepto> ordenarConceptos(Map<String, int[]> cants, Map<String, BigDecimal> tots) {
        List<FilaConcepto> lista = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : tots.entrySet()) {
            lista.add(new FilaConcepto(e.getKey(), cants.get(e.getKey())[0], e.getValue().setScale(2, RoundingMode.HALF_UP)));
        }
        lista.sort(Comparator.comparing(FilaConcepto::getTotal).reversed());
        return lista;
    }

    // ---------- Exportación PDF (OpenPDF 2.0.3) ----------

    public byte[] exportarVentasPdf(LocalDate desde, LocalDate hasta) {
        ReporteVentas r = reporteVentas(desde, hasta);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.LETTER, 40, 40, 40, 40);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();
            Font titulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(14, 90, 82));
            Font sub = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.DARK_GRAY);
            Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
            Font enc = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);

            doc.add(new Paragraph("Clínica Veterinaria Mascotas — Reporte de Ventas", titulo));
            doc.add(new Paragraph("Periodo: " + desde.format(FECHA) + " al " + hasta.format(FECHA)
                    + " · Tickets pagados: " + r.getCantidadTickets() + " (excluye cancelados)", normal));
            doc.add(Chunk.NEWLINE);

            doc.add(new Paragraph("Total ventas: $" + r.getTotalVentas()
                    + "  |  Efectivo: $" + r.getTotalEfectivo()
                    + "  |  Transferencia: $" + r.getTotalTransferencia()
                    + "  |  Tarjeta: $" + r.getTotalTarjeta(), sub));
            doc.add(Chunk.NEWLINE);

            agregarTablaConceptos(doc, "Desglose por servicio", r.getServicios(), sub, enc, normal);
            agregarTablaConceptos(doc, "Desglose por producto", r.getProductos(), sub, enc, normal);
        } catch (DocumentException e) {
            throw new IllegalStateException("No se pudo generar el PDF del reporte.", e);
        } finally {
            doc.close();
        }
        return out.toByteArray();
    }

    private static void agregarTablaConceptos(Document doc, String titulo, List<FilaConcepto> filas,
                                              Font sub, Font enc, Font normal) throws DocumentException {
        doc.add(new Paragraph(titulo, sub));
        if (filas.isEmpty()) {
            doc.add(new Paragraph("Sin registros en este periodo.", normal));
            doc.add(Chunk.NEWLINE);
            return;
        }
        PdfPTable t = new PdfPTable(new float[]{3.5f, 1.0f, 1.5f});
        t.setWidthPercentage(100);
        t.setSpacingBefore(4f);
        t.setSpacingAfter(12f);
        Color verde = new Color(14, 90, 82);
        for (String h : new String[]{"Concepto", "Cantidad", "Subtotal"}) {
            PdfPCell c = new PdfPCell(new Phrase(h, enc));
            c.setBackgroundColor(verde);
            c.setPadding(5f);
            t.addCell(c);
        }
        for (FilaConcepto f : filas) {
            t.addCell(celda(f.getNombre(), normal));
            t.addCell(celda(String.valueOf(f.getCantidad()), normal));
            t.addCell(celda("$" + f.getTotal(), normal));
        }
        doc.add(t);
    }

    private static PdfPCell celda(String txt, Font f) {
        PdfPCell c = new PdfPCell(new Phrase(txt, f));
        c.setPadding(4f);
        return c;
    }

    // ---------- Exportación Excel (Apache POI .xlsx) ----------

    public byte[] exportarVentasExcel(LocalDate desde, LocalDate hasta) {
        ReporteVentas r = reporteVentas(desde, hasta);
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet res = wb.createSheet("Resumen");
            fila(res, 0, "Periodo", desde.format(FECHA) + " al " + hasta.format(FECHA));
            fila(res, 1, "Tickets pagados", r.getCantidadTickets());
            fila(res, 2, "Total efectivo", r.getTotalEfectivo().doubleValue());
            fila(res, 3, "Total transferencia", r.getTotalTransferencia().doubleValue());
            fila(res, 4, "Total tarjeta", r.getTotalTarjeta().doubleValue());
            fila(res, 5, "TOTAL VENTAS", r.getTotalVentas().doubleValue());

            llenarHojaConceptos(wb.createSheet("Servicios"), r.getServicios());
            llenarHojaConceptos(wb.createSheet("Productos"), r.getProductos());

            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar el Excel del reporte.", e);
        }
    }

    private static void llenarHojaConceptos(Sheet s, List<FilaConcepto> filas) {
        Row h = s.createRow(0);
        h.createCell(0).setCellValue("Concepto");
        h.createCell(1).setCellValue("Cantidad");
        h.createCell(2).setCellValue("Subtotal");
        int i = 1;
        for (FilaConcepto f : filas) {
            Row r = s.createRow(i++);
            r.createCell(0).setCellValue(f.getNombre());
            r.createCell(1).setCellValue(f.getCantidad());
            r.createCell(2).setCellValue(f.getTotal().doubleValue());
        }
    }

    private static void fila(Sheet s, int idx, String k, Object v) {
        Row r = s.createRow(idx);
        r.createCell(0).setCellValue(k);
        if (v instanceof Number n) r.createCell(1).setCellValue(n.doubleValue());
        else r.createCell(1).setCellValue(String.valueOf(v));
    }

    // ---------- 8.2 Reporte de citas ----------

    public ReporteCitas reporteCitas(LocalDate desde, LocalDate hasta, Long vetId) {
        validarRango(desde, hasta);
        LocalDateTime a = desde.atStartOfDay();
        LocalDateTime b = hasta.atTime(LocalTime.MAX);
        List<Cita> lista = vetId == null
                ? citas.findByInicioBetweenOrderByInicio(a, b)
                : citas.findByVeterinarioIdAndInicioBetweenOrderByInicio(vetId, a, b);

        LocalDateTime ahora = LocalDateTime.now();
        int atendidas = 0, canceladas = 0, noAsistidas = 0, evaluables = 0;
        for (Cita c : lista) {
            if (c.getEstado() == EstadoCita.ATENDIDA) atendidas++;
            else if (c.getEstado() == EstadoCita.CANCELADA) canceladas++;
            else if (c.getEstado() == EstadoCita.NO_ASISTIO) noAsistidas++;

            // Excluye citas pendientes o confirmadas futuras del denominador de inasistencia
            boolean futuraPendiente = c.getEstado().esPendiente() && c.getInicio().isAfter(ahora);
            if (!futuraPendiente) evaluables++;
        }
        BigDecimal pct = evaluables == 0
                ? BigDecimal.ZERO.setScale(1)
                : BigDecimal.valueOf(noAsistidas * 100.0 / evaluables).setScale(1, RoundingMode.HALF_UP);
        return new ReporteCitas(desde, hasta, lista.size(), atendidas, canceladas, noAsistidas, evaluables, pct);
    }
}
