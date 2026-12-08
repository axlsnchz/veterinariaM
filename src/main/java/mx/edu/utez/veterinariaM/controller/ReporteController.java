package mx.edu.utez.veterinariaM.controller;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.service.ReglaException;
import mx.edu.utez.veterinariaM.service.ReporteService;
import mx.edu.utez.veterinariaM.service.UsuarioService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;

/** Módulo 8: Reportes de ventas y de citas (solo ADMIN). */
@Controller
@RequestMapping("/reportes")
@RequiredArgsConstructor
public class ReporteController {
    private static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ReporteService reportes;
    private final UsuarioService usuarios;

    @GetMapping
    public String raiz() {
        return "redirect:/reportes/ventas";
    }

    @GetMapping("/ventas")
    public String ventas(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                         Model model) {
        LocalDate hoy = LocalDate.now();
        if (desde == null) desde = hoy.withDayOfMonth(1);
        if (hasta == null) hasta = hoy;
        model.addAttribute("desde", desde);
        model.addAttribute("hasta", hasta);
        try {
            model.addAttribute("rep", reportes.reporteVentas(desde, hasta));
        } catch (ReglaException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "reportes/ventas";
    }

    @GetMapping("/ventas/pdf")
    public ResponseEntity<byte[]> ventasPdf(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_PDF);
        h.setContentDisposition(ContentDisposition.inline().filename("reporte-ventas-" + desde + "-a-" + hasta + ".pdf").build());
        return ResponseEntity.ok().headers(h).body(reportes.exportarVentasPdf(desde, hasta));
    }

    @GetMapping("/ventas/excel")
    public ResponseEntity<byte[]> ventasExcel(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(XLSX);
        h.setContentDisposition(ContentDisposition.attachment().filename("reporte-ventas-" + desde + "-a-" + hasta + ".xlsx").build());
        return ResponseEntity.ok().headers(h).body(reportes.exportarVentasExcel(desde, hasta));
    }

    @GetMapping("/citas")
    public String citas(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                        @RequestParam(required = false) Long vetId, Model model) {
        LocalDate hoy = LocalDate.now();
        if (desde == null) desde = hoy.withDayOfMonth(1);
        if (hasta == null) hasta = hoy;
        model.addAttribute("desde", desde);
        model.addAttribute("hasta", hasta);
        model.addAttribute("vetId", vetId);
        model.addAttribute("veterinarios", usuarios.veterinarios());
        try {
            model.addAttribute("rep", reportes.reporteCitas(desde, hasta, vetId));
        } catch (ReglaException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "reportes/citas";
    }
}
