package mx.edu.utez.veterinariaM.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.*;
import mx.edu.utez.veterinariaM.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

/** Módulo 5: Caja (cobros, tickets, cancelaciones, ventas y corte de caja). */
@Service
@Transactional
@RequiredArgsConstructor
public class CajaService {
    public static final BigDecimal TASA_IVA = new BigDecimal("0.16");
    public static final int POR_PAGINA = 10;
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CargoPendienteRepository cargos;
    private final TicketRepository tickets;
    private final CorteCajaRepository cortes;
    private final ProductoRepository productos;
    private final UsuarioRepository usuarios;
    private final CitaService citas;
    private final ProductoService productoService;

    @Getter
    @AllArgsConstructor
    public static class CitaPendiente {
        private final Cita cita;
        private final List<CargoPendiente> cargos;
        private final BigDecimal totalEstimado;
    }

    @Getter
    @AllArgsConstructor
    public static class ResultadoCobro {
        private final Ticket ticket;
        private final List<String> alertasBajoStock;
    }

    @Getter
    @AllArgsConstructor
    public static class ResumenVentas {
        private final LocalDate desde;
        private final LocalDate hasta;
        private final BigDecimal totalEfectivo;
        private final BigDecimal totalTransferencia;
        private final BigDecimal totalTarjeta;
        private final BigDecimal totalVentas;
        private final int cantidadTickets;
    }

    // ---------- 5.1 Cargos pendientes ----------

    @Transactional(readOnly = true)
    public List<CitaPendiente> citasPendientes() {
        List<CargoPendiente> todos = cargos.findByEstadoOrderByCreadoEnDescIdDesc(EstadoCargo.PENDIENTE);
        Map<Long, List<CargoPendiente>> porCita = new LinkedHashMap<>();
        for (CargoPendiente c : todos) {
            porCita.computeIfAbsent(c.getCita().getId(), k -> new ArrayList<>()).add(c);
        }
        List<CitaPendiente> res = new ArrayList<>();
        for (List<CargoPendiente> lista : porCita.values()) {
            BigDecimal est = BigDecimal.ZERO;
            for (CargoPendiente c : lista) {
                BigDecimal sub = c.getPrecioUnitario().multiply(BigDecimal.valueOf(c.getCantidad()));
                est = est.add(c.isAplicaIva() ? sub.multiply(BigDecimal.ONE.add(TASA_IVA)) : sub);
            }
            res.add(new CitaPendiente(lista.get(0).getCita(), lista, est.setScale(2, RoundingMode.HALF_UP)));
        }
        return res;
    }

    @Transactional(readOnly = true)
    public List<CargoPendiente> cargosPendientesDeCita(Long citaId) {
        return cargos.findByCitaIdAndEstadoOrderById(citaId, EstadoCargo.PENDIENTE);
    }

    @Transactional(readOnly = true)
    public Ticket obtenerTicket(Long id) {
        return tickets.findById(id).orElseThrow(() -> new ReglaException("Ese ticket no existe."));
    }

    @Transactional(readOnly = true)
    public CorteCaja obtenerCorte(Long id) {
        return cortes.findById(id).orElseThrow(() -> new ReglaException("Ese corte de caja no existe."));
    }

    // ---------- 5.1 y 5.2 Cobro y emisión de ticket (una sola transacción) ----------

    public ResultadoCobro cobrar(CobroForm f, Long usuarioId) {
        BigDecimal descPct = porcentaje(f.getDescuentoPorcentaje());
        MetodoPago metodo = metodoPago(f.getMetodoPago());
        String referencia = null;
        if (metodo != MetodoPago.EFECTIVO) {
            referencia = f.getReferenciaPago() == null ? "" : f.getReferenciaPago().trim();
            if (referencia.isEmpty()) {
                throw new ReglaException("referenciaPago", "Captura la referencia o folio de autorización (nunca datos bancarios).");
            }
            if (referencia.length() > 60) {
                throw new ReglaException("referenciaPago", "La referencia admite hasta 60 caracteres.");
            }
        }

        Cita cita = null;
        Cliente cliente = null;
        List<CargoPendiente> pendientes = List.of();
        if (f.getCitaId() != null) {
            cita = citas.obtener(f.getCitaId(), null);
            cliente = cita.getMascota().getCliente();
            pendientes = cargos.findByCitaIdAndEstadoOrderById(cita.getId(), EstadoCargo.PENDIENTE);
            if (pendientes.isEmpty()) {
                throw new ReglaException("Esta cita ya no tiene cargos pendientes de cobro.");
            }
        }

        List<TicketRenglon> renglones = new ArrayList<>();
        // Consolidado por productoId para mostrar una sola alerta por producto con su existencia final
        Map<Long, String> alertasPorProducto = new LinkedHashMap<>();
        String motivoSalida = cita != null ? "Venta de consulta (cita #" + cita.getId() + ")" : "Venta de mostrador";

        // 1) Cargos pendientes de la cita
        for (CargoPendiente cp : pendientes) {
            if (cp.getProducto() != null) {
                ProductoService.ResultadoSalida sal = productoService.descontar(
                        cp.getProducto().getId(), cp.getCantidad(), usuarioId, motivoSalida);
                if (sal.alertaBajoStock()) {
                    alertasPorProducto.put(sal.producto().getId(),
                            sal.producto().getNombre() + " (quedaron " + sal.existenciaRestante() + ")");
                }
            }
            cp.setEstado(EstadoCargo.COBRADO);
            cargos.save(cp);

            TicketRenglon r = new TicketRenglon();
            r.setCargoPendiente(cp);
            r.setServicio(cp.getServicio());
            r.setProducto(cp.getProducto());
            r.setDescripcion(cp.getDescripcion());
            r.setCantidad(cp.getCantidad());
            r.setPrecioUnitario(cp.getPrecioUnitario());
            r.setAplicaIva(cp.isAplicaIva());
            r.setSubtotal(cp.getPrecioUnitario().multiply(BigDecimal.valueOf(cp.getCantidad())).setScale(2, RoundingMode.HALF_UP));
            renglones.add(r);
        }

        // 2) Productos adicionales del formulario (IVA = Sí)
        List<CobroForm.CobroProductoForm> extras = f.getProductos() == null ? List.of() : f.getProductos();
        int idx = 0;
        for (CobroForm.CobroProductoForm pf : extras) {
            idx++;
            if (pf == null || pf.isVacio()) continue;
            String pIdTxt = pf.getProductoId() == null ? "" : pf.getProductoId().trim();
            if (pIdTxt.isEmpty()) throw new ReglaException("Producto #" + idx + ": elige un producto del inventario.");
            Long prodId;
            try {
                prodId = Long.parseLong(pIdTxt);
            } catch (NumberFormatException e) {
                throw new ReglaException("Producto #" + idx + ": producto no válido.");
            }
            String cantTxt = pf.getCantidad() == null ? "" : pf.getCantidad().trim();
            if (!cantTxt.matches("\\d{1,6}")) throw new ReglaException("Producto #" + idx + ": la cantidad debe ser un entero positivo.");
            int cant = Integer.parseInt(cantTxt);
            if (cant <= 0) throw new ReglaException("Producto #" + idx + ": la cantidad debe ser mayor a 0.");

            ProductoService.ResultadoSalida sal = productoService.descontar(prodId, cant, usuarioId, motivoSalida);
            Producto p = sal.producto();
            if (sal.alertaBajoStock()) {
                alertasPorProducto.put(p.getId(), p.getNombre() + " (quedaron " + sal.existenciaRestante() + ")");
            }
            TicketRenglon r = new TicketRenglon();
            r.setProducto(p);
            r.setDescripcion(p.getNombre());
            r.setCantidad(cant);
            r.setPrecioUnitario(p.getPrecioVenta());
            r.setAplicaIva(true);
            r.setSubtotal(p.getPrecioVenta().multiply(BigDecimal.valueOf(cant)).setScale(2, RoundingMode.HALF_UP));
            renglones.add(r);
        }

        if (renglones.isEmpty()) {
            throw new ReglaException("Agrega al menos un producto o selecciona una cita con cargos pendientes.");
        }

        // 3) Totales (IVA 16% solo sobre renglones con aplicaIva, aplicando descuento proporcional)
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal baseIva = BigDecimal.ZERO;
        for (TicketRenglon r : renglones) {
            subtotal = subtotal.add(r.getSubtotal());
            if (r.isAplicaIva()) baseIva = baseIva.add(r.getSubtotal());
        }
        BigDecimal factorDesc = descPct.divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP);
        BigDecimal descuentoMonto = subtotal.multiply(factorDesc).setScale(2, RoundingMode.HALF_UP);
        BigDecimal baseIvaConDesc = baseIva.multiply(BigDecimal.ONE.subtract(factorDesc));
        BigDecimal iva = baseIvaConDesc.multiply(TASA_IVA).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.subtract(descuentoMonto).add(iva).setScale(2, RoundingMode.HALF_UP);

        BigDecimal recibido = null;
        BigDecimal cambio = null;
        if (metodo == MetodoPago.EFECTIVO) {
            recibido = dinero(f.getMontoRecibido(), "montoRecibido", "El monto recibido");
            if (recibido.compareTo(total) < 0) {
                throw new ReglaException("montoRecibido", "El monto recibido ($" + recibido + ") es menor al total ($" + total + ").");
            }
            cambio = recibido.subtract(total).setScale(2, RoundingMode.HALF_UP);
        }

        Ticket t = new Ticket();
        t.setCita(cita);
        t.setCliente(cliente);
        t.setSubtotal(subtotal);
        t.setDescuentoPorcentaje(descPct);
        t.setDescuentoMonto(descuentoMonto);
        t.setIva(iva);
        t.setTotal(total);
        t.setMetodoPago(metodo);
        t.setMontoRecibido(recibido);
        t.setCambio(cambio);
        t.setReferenciaPago(referencia);
        t.setEstado(EstadoTicket.PAGADO);
        t.setCreadoPor(usuarios.getReferenceById(usuarioId));
        t.setCreadoEn(LocalDateTime.now());
        for (TicketRenglon r : renglones) {
            r.setTicket(t);
            t.getRenglones().add(r);
        }
        tickets.save(t);
        t.setFolio(String.format("TKT-%05d", t.getId()));
        tickets.save(t);

        return new ResultadoCobro(t, new ArrayList<>(alertasPorProducto.values()));
    }

    // ---------- Cancelación de ticket (solo ADMIN) ----------

    public Ticket cancelarTicket(Long ticketId, String motivo, Long adminId) {
        Ticket t = obtenerTicket(ticketId);
        if (t.getEstado() == EstadoTicket.CANCELADO) {
            throw new ReglaException("Este ticket ya está cancelado.");
        }
        String m = motivo == null ? "" : motivo.trim();
        if (m.length() < 5 || m.length() > 250) {
            throw new ReglaException("motivo", "Escribe el motivo de la cancelación (entre 5 y 250 caracteres).");
        }
        t.setEstado(EstadoTicket.CANCELADO);
        t.setMotivoCancelacion(m);
        t.setCanceladoPor(usuarios.getReferenceById(adminId));
        t.setCanceladoEn(LocalDateTime.now());
        tickets.save(t);

        // Regresa existencia de productos vendidos con ENTRADA y motivo "Cancelación de ticket"
        for (TicketRenglon r : t.getRenglones()) {
            if (r.getProducto() != null) {
                productoService.devolverPorCancelacion(
                        r.getProducto().getId(), r.getCantidad(), adminId, "Cancelación de ticket " + t.getFolio());
            }
        }
        return t;
    }

    // ---------- 5.4 Ventas y corte de caja ----------

    @Transactional(readOnly = true)
    public ResumenVentas resumenVentas(LocalDate desde, LocalDate hasta) {
        LocalDateTime a = desde.atStartOfDay();
        LocalDateTime b = hasta.atTime(LocalTime.MAX);
        List<Ticket> pagados = tickets.findByEstadoAndCreadoEnBetweenOrderByCreadoEnDesc(EstadoTicket.PAGADO, a, b);
        BigDecimal ef = BigDecimal.ZERO, tr = BigDecimal.ZERO, ta = BigDecimal.ZERO;
        for (Ticket t : pagados) {
            switch (t.getMetodoPago()) {
                case EFECTIVO -> ef = ef.add(t.getTotal());
                case TRANSFERENCIA -> tr = tr.add(t.getTotal());
                case TARJETA -> ta = ta.add(t.getTotal());
            }
        }
        BigDecimal tot = ef.add(tr).add(ta).setScale(2, RoundingMode.HALF_UP);
        return new ResumenVentas(desde, hasta,
                ef.setScale(2, RoundingMode.HALF_UP),
                tr.setScale(2, RoundingMode.HALF_UP),
                ta.setScale(2, RoundingMode.HALF_UP),
                tot, pagados.size());
    }

    @Transactional(readOnly = true)
    public Page<Ticket> listarTickets(LocalDate desde, LocalDate hasta, int pagina) {
        return tickets.findByCreadoEnBetweenOrderByCreadoEnDescIdDesc(
                desde.atStartOfDay(), hasta.atTime(LocalTime.MAX), PageRequest.of(Math.max(pagina, 0), POR_PAGINA));
    }

    @Transactional(readOnly = true)
    public List<CorteCaja> cortesDelDia(LocalDate fecha) {
        return cortes.findByFechaCorteOrderByCreadoEnDescIdDesc(fecha);
    }

    @Transactional(readOnly = true)
    public Page<CorteCaja> cortesHistoricos(int pagina) {
        return cortes.findAllByOrderByCreadoEnDescIdDesc(PageRequest.of(Math.max(pagina, 0), POR_PAGINA));
    }

    public CorteCaja registrarCorte(CorteForm f, Long usuarioId) {
        LocalDate hoy = LocalDate.now();
        BigDecimal contado = dinero(f.getEfectivoContado(), "efectivoContado", "El efectivo contado");
        String obs = f.getObservaciones() == null || f.getObservaciones().isBlank() ? null : f.getObservaciones().trim();
        if (obs != null && obs.length() > 300) {
            throw new ReglaException("observaciones", "Las observaciones admiten hasta 300 caracteres.");
        }
        ResumenVentas r = resumenVentas(hoy, hoy);
        CorteCaja c = new CorteCaja();
        c.setFechaCorte(hoy);
        c.setEfectivoEsperado(r.getTotalEfectivo());
        c.setEfectivoContado(contado);
        c.setDiferencia(contado.subtract(r.getTotalEfectivo()).setScale(2, RoundingMode.HALF_UP));
        c.setTotalTransferencia(r.getTotalTransferencia());
        c.setTotalTarjeta(r.getTotalTarjeta());
        c.setTotalVentas(r.getTotalVentas());
        c.setCantidadTickets(r.getCantidadTickets());
        c.setObservaciones(obs);
        c.setCreadoPor(usuarios.getReferenceById(usuarioId));
        c.setCreadoEn(LocalDateTime.now());
        return cortes.save(c);
    }

    // ---------- PDFs (OpenPDF 2.0.3) ----------

    @Transactional(readOnly = true)
    public byte[] generarPdfTicket(Long ticketId) {
        Ticket t = obtenerTicket(ticketId);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.LETTER, 42, 42, 42, 42);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();
            Font titulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(14, 90, 82));
            Font sub = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.DARK_GRAY);
            Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
            Font gris = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(79, 97, 94));
            Font enc = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);

            doc.add(new Paragraph("Clínica Veterinaria Mascotas", titulo));
            doc.add(new Paragraph("Ticket " + t.getFolio() + " · " + t.getCreadoEn().format(FECHA_HORA) + " · Estado: " + t.getEstado().getTexto(), gris));
            if (t.getCliente() != null) {
                doc.add(new Paragraph("Cliente: " + t.getCliente().getNombreCompleto(), normal));
            } else {
                doc.add(new Paragraph("Venta de mostrador", normal));
            }
            doc.add(new Paragraph("Atendió: " + t.getCreadoPor().getNombre() + " " + t.getCreadoPor().getApellidos(), gris));
            doc.add(Chunk.NEWLINE);

            PdfPTable tabla = new PdfPTable(new float[]{3.2f, 0.8f, 1.3f, 0.8f, 1.4f});
            tabla.setWidthPercentage(100);
            tabla.setSpacingAfter(12f);
            Color verde = new Color(14, 90, 82);
            for (String h : new String[]{"Concepto", "Cant.", "Precio", "IVA", "Subtotal"}) {
                PdfPCell c = new PdfPCell(new Phrase(h, enc));
                c.setBackgroundColor(verde);
                c.setPadding(5f);
                tabla.addCell(c);
            }
            for (TicketRenglon r : t.getRenglones()) {
                tabla.addCell(celda(r.getDescripcion(), normal));
                tabla.addCell(celda(String.valueOf(r.getCantidad()), normal));
                tabla.addCell(celda("$" + r.getPrecioUnitario(), normal));
                tabla.addCell(celda(r.isAplicaIva() ? "Sí" : "No", normal));
                tabla.addCell(celda("$" + r.getSubtotal(), normal));
            }
            doc.add(tabla);

            doc.add(new Paragraph("Subtotal: $" + t.getSubtotal(), normal));
            if (t.getDescuentoMonto().signum() > 0) {
                doc.add(new Paragraph("Descuento (" + t.getDescuentoPorcentaje() + "%): -$" + t.getDescuentoMonto(), normal));
            }
            doc.add(new Paragraph("IVA (16%): $" + t.getIva(), normal));
            doc.add(new Paragraph("TOTAL: $" + t.getTotal(), sub));
            doc.add(new Paragraph("Método de pago: " + t.getMetodoPago().getTexto()
                    + (t.getMetodoPago() == MetodoPago.EFECTIVO
                    ? " · Recibido: $" + t.getMontoRecibido() + " · Cambio: $" + t.getCambio()
                    : " · Referencia: " + t.getReferenciaPago()), normal));
            if (t.getEstado() == EstadoTicket.CANCELADO) {
                doc.add(Chunk.NEWLINE);
                doc.add(new Paragraph("TICKET CANCELADO · Motivo: " + t.getMotivoCancelacion(), sub));
            }
        } catch (DocumentException e) {
            throw new IllegalStateException("No se pudo generar el PDF del ticket.", e);
        } finally {
            doc.close();
        }
        return out.toByteArray();
    }

    @Transactional(readOnly = true)
    public byte[] generarPdfCorte(Long corteId) {
        CorteCaja c = obtenerCorte(corteId);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.LETTER, 42, 42, 42, 42);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();
            Font titulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(14, 90, 82));
            Font sub = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.DARK_GRAY);
            Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
            Font gris = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(79, 97, 94));

            doc.add(new Paragraph("Clínica Veterinaria Mascotas — Corte de Caja", titulo));
            doc.add(new Paragraph("Folio " + c.getFolio() + " · Fecha del corte: " + c.getFechaCorte().format(FECHA)
                    + " · Generado: " + c.getCreadoEn().format(FECHA_HORA), gris));
            doc.add(new Paragraph("Responsable: " + c.getCreadoPor().getNombre() + " " + c.getCreadoPor().getApellidos(), normal));
            doc.add(Chunk.NEWLINE);

            PdfPTable tabla = new PdfPTable(new float[]{2.5f, 1.5f});
            tabla.setWidthPercentage(80);
            tabla.addCell(celda("Tickets pagados", normal));
            tabla.addCell(celda(String.valueOf(c.getCantidadTickets()), normal));
            tabla.addCell(celda("Efectivo esperado", normal));
            tabla.addCell(celda("$" + c.getEfectivoEsperado(), normal));
            tabla.addCell(celda("Efectivo contado", normal));
            tabla.addCell(celda("$" + c.getEfectivoContado(), normal));
            tabla.addCell(celda("Diferencia (contado - esperado)", sub));
            tabla.addCell(celda(c.getDiferenciaTexto(), sub));
            tabla.addCell(celda("Total transferencia", normal));
            tabla.addCell(celda("$" + c.getTotalTransferencia(), normal));
            tabla.addCell(celda("Total tarjeta", normal));
            tabla.addCell(celda("$" + c.getTotalTarjeta(), normal));
            tabla.addCell(celda("TOTAL VENTAS", sub));
            tabla.addCell(celda("$" + c.getTotalVentas(), sub));
            doc.add(tabla);

            if (c.getObservaciones() != null && !c.getObservaciones().isBlank()) {
                doc.add(Chunk.NEWLINE);
                doc.add(new Paragraph("Observaciones: " + c.getObservaciones(), normal));
            }
        } catch (DocumentException e) {
            throw new IllegalStateException("No se pudo generar el PDF del corte.", e);
        } finally {
            doc.close();
        }
        return out.toByteArray();
    }

    private static PdfPCell celda(String texto, Font f) {
        PdfPCell c = new PdfPCell(new Phrase(texto, f));
        c.setPadding(5f);
        c.setBorderColor(new Color(201, 216, 213));
        return c;
    }

    private static BigDecimal porcentaje(String texto) {
        if (texto == null || texto.isBlank()) return BigDecimal.ZERO.setScale(2);
        String t = texto.trim();
        if (!t.matches("\\d{1,3}(\\.\\d{1,2})?")) {
            throw new ReglaException("descuentoPorcentaje", "El descuento debe ser un número entre 0 y 100.");
        }
        BigDecimal p = new BigDecimal(t);
        if (p.compareTo(BigDecimal.ZERO) < 0 || p.compareTo(new BigDecimal("100")) > 0) {
            throw new ReglaException("descuentoPorcentaje", "El descuento debe estar entre 0 y 100%.");
        }
        return p.setScale(2);
    }

    private static MetodoPago metodoPago(String texto) {
        try {
            return MetodoPago.valueOf(texto == null ? "" : texto.trim());
        } catch (IllegalArgumentException e) {
            throw new ReglaException("metodoPago", "Elige un método de pago válido.");
        }
    }

    private static BigDecimal dinero(String texto, String campo, String etiqueta) {
        String t = texto == null ? "" : texto.trim();
        if (t.isEmpty()) throw new ReglaException(campo, etiqueta + " es obligatorio.");
        if (!t.matches("\\d{1,8}(\\.\\d{1,2})?")) {
            throw new ReglaException(campo, etiqueta + " debe ser un número válido (hasta 2 decimales).");
        }
        return new BigDecimal(t).setScale(2);
    }
}
