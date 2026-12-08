package mx.edu.utez.veterinariaM.controller;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.*;
import mx.edu.utez.veterinariaM.service.CajaService;
import mx.edu.utez.veterinariaM.service.CitaService;
import mx.edu.utez.veterinariaM.service.ProductoService;
import mx.edu.utez.veterinariaM.service.ReglaException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

/** Módulo 5: Caja (cobros, tickets, cancelaciones, ventas y corte de caja). */
@Controller
@RequestMapping("/caja")
@RequiredArgsConstructor
public class CajaController {
    private final CajaService caja;
    private final CitaService citas;
    private final ProductoService productos;

    // ---------- 5.4 Resumen de ventas y panel de caja ----------

    @GetMapping
    public String inicio(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                         @RequestParam(defaultValue = "0") int pagina,
                         @SessionAttribute("yo") SesionUsuario yo, Model model) {
        LocalDate hoy = LocalDate.now();
        // RECEPCIONISTA solo consulta el día actual (filtrado en servidor)
        if (yo.getRol() != Rol.ADMIN) {
            desde = hoy;
            hasta = hoy;
        } else {
            if (desde == null) desde = hoy;
            if (hasta == null) hasta = hoy;
            if (hasta.isBefore(desde)) hasta = desde;
        }
        model.addAttribute("desde", desde);
        model.addAttribute("hasta", hasta);
        model.addAttribute("resumen", caja.resumenVentas(desde, hasta));
        model.addAttribute("tickets", caja.listarTickets(desde, hasta, pagina));
        if (yo.es("RECEPCIONISTA")) {
            model.addAttribute("pendientes", caja.citasPendientes());
            model.addAttribute("cortesHoy", caja.cortesDelDia(hoy));
        }
        return "caja/inicio";
    }

    // ---------- 5.1 y 5.2 Cobro y pago (solo RECEPCIONISTA) ----------

    @GetMapping("/cobrar")
    public String cobrarForm(@RequestParam(required = false) Long citaId, Model model) {
        CobroForm form = new CobroForm();
        form.setCitaId(citaId);
        form.rellenar();
        return vistaCobro(form, model);
    }

    @PostMapping("/cobrar")
    public String cobrar(@ModelAttribute("form") CobroForm form, @SessionAttribute("yo") SesionUsuario yo,
                         Model model, RedirectAttributes ra) {
        try {
            CajaService.ResultadoCobro res = caja.cobrar(form, yo.getId());
            ra.addFlashAttribute("ok", "Pago registrado. Ticket " + res.getTicket().getFolio() + " por $" + res.getTicket().getTotal() + ".");
            if (!res.getAlertasBajoStock().isEmpty()) {
                ra.addFlashAttribute("alertaStock", "Alerta de bajo stock tras esta venta: " + String.join(", ", res.getAlertasBajoStock()) + ".");
            }
            return "redirect:/caja/tickets/" + res.getTicket().getId();
        } catch (ReglaException e) {
            form.rellenar();
            model.addAttribute("error", e.getMessage());
            model.addAttribute("campoError", e.getCampo());
            return vistaCobro(form, model);
        }
    }

    private String vistaCobro(CobroForm form, Model model) {
        model.addAttribute("form", form);
        model.addAttribute("metodos", MetodoPago.values());
        model.addAttribute("productos", productos.activos());
        if (form.getCitaId() != null) {
            model.addAttribute("cita", citas.obtener(form.getCitaId(), null));
            model.addAttribute("cargos", caja.cargosPendientesDeCita(form.getCitaId()));
        }
        return "caja/cobrar";
    }

    // ---------- Ticket imprimible, PDF y cancelación (ADMIN) ----------

    @GetMapping("/tickets/{id}")
    public String ticket(@PathVariable Long id, Model model) {
        model.addAttribute("t", caja.obtenerTicket(id));
        return "caja/ticket";
    }

    @GetMapping("/tickets/{id}/pdf")
    public ResponseEntity<byte[]> ticketPdf(@PathVariable Long id) {
        Ticket t = caja.obtenerTicket(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.inline().filename(t.getFolio() + ".pdf").build());
        return ResponseEntity.ok().headers(headers).body(caja.generarPdfTicket(id));
    }

    @PostMapping("/tickets/{id}/cancelar")
    public String cancelarTicket(@PathVariable Long id, @RequestParam(required = false) String motivo,
                                 @SessionAttribute("yo") SesionUsuario yo, RedirectAttributes ra) {
        try {
            Ticket t = caja.cancelarTicket(id, motivo, yo.getId());
            ra.addFlashAttribute("ok", "Ticket " + t.getFolio() + " cancelado. Los productos vendidos regresaron al inventario.");
        } catch (ReglaException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/caja/tickets/" + id;
    }

    // ---------- 5.4 Corte de caja ----------

    @GetMapping("/corte")
    public String corteForm(Model model) {
        LocalDate hoy = LocalDate.now();
        model.addAttribute("resumen", caja.resumenVentas(hoy, hoy));
        model.addAttribute("form", new CorteForm());
        return "caja/corte";
    }

    @PostMapping("/corte")
    public String registrarCorte(@ModelAttribute("form") CorteForm form, @SessionAttribute("yo") SesionUsuario yo,
                                 Model model, RedirectAttributes ra) {
        try {
            CorteCaja c = caja.registrarCorte(form, yo.getId());
            ra.addFlashAttribute("ok", "Corte " + c.getFolio() + " registrado. Diferencia en efectivo: " + c.getDiferenciaTexto() + ".");
            return "redirect:/caja";
        } catch (ReglaException e) {
            LocalDate hoy = LocalDate.now();
            model.addAttribute("resumen", caja.resumenVentas(hoy, hoy));
            model.addAttribute("form", form);
            model.addAttribute("error", e.getMessage());
            model.addAttribute("campoError", e.getCampo());
            return "caja/corte";
        }
    }

    @GetMapping("/cortes")
    public String cortesHistoricos(@RequestParam(defaultValue = "0") int pagina, Model model) {
        model.addAttribute("pagina", caja.cortesHistoricos(pagina));
        return "caja/cortes";
    }

    @GetMapping("/cortes/{id}/pdf")
    public ResponseEntity<byte[]> cortePdf(@PathVariable Long id) {
        CorteCaja c = caja.obtenerCorte(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.inline().filename(c.getFolio() + ".pdf").build());
        return ResponseEntity.ok().headers(headers).body(caja.generarPdfCorte(id));
    }
}
