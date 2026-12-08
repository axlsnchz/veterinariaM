package mx.edu.utez.veterinariaM.controller;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.*;
import mx.edu.utez.veterinariaM.repository.ConsultaRepository;
import mx.edu.utez.veterinariaM.repository.MascotaRepository;
import mx.edu.utez.veterinariaM.repository.TicketRepository;
import mx.edu.utez.veterinariaM.repository.VacunacionRepository;
import mx.edu.utez.veterinariaM.service.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/** Portal del cliente: sus mascotas y sus citas. */
@Controller
@RequestMapping("/portal")
@RequiredArgsConstructor
public class PortalController {
    private final ClienteService clientes;
    private final CitaService citas;
    private final UsuarioService usuarios;
    private final MascotaRepository mascotas;
    private final ConsultaRepository consultas;
    private final VacunacionRepository vacunaciones;
    private final RecetaService recetas;
    private final TicketRepository tickets;
    private final CajaService caja;

    @GetMapping
    public String inicio(@SessionAttribute("yo") SesionUsuario yo, Model model) {
        Cliente c = clientes.porUsuario(yo.getId());
        LocalDateTime ahora = LocalDateTime.now();
        List<Cita> todas = citas.citasDeCliente(c.getId());
        List<Cita> proximas = todas.stream()
                .filter(x -> x.getEstado().esPendiente() && x.getInicio().isAfter(ahora))
                .sorted(Comparator.comparing(Cita::getInicio)).toList();
        model.addAttribute("cliente", c);
        model.addAttribute("mascotas", mascotasDe(c));
        model.addAttribute("proximas", proximas);
        model.addAttribute("anteriores", todas.stream().filter(x -> !proximas.contains(x)).limit(10).toList());
        model.addAttribute("limiteCambios", ahora.plusHours(2));
        model.addAttribute("maximo", CitaService.MAX_PENDIENTES_CLIENTE);
        return "portal/inicio";
    }

    @GetMapping({"/citas/nueva", "/citas/{id}/reprogramar"})
    public String formulario(@PathVariable(required = false) Long id, @ModelAttribute("form") CitaForm form,
                             @SessionAttribute("yo") SesionUsuario yo, Model model) {
        Cliente c = clientes.porUsuario(yo.getId());
        if (id != null) {
            form.setCitaId(id);
            if (form.getMascotaId() == null) CitaController.precargar(form, citas.obtener(id, c.getId()));
        }
        CitaController.llenar(model, form, mascotasDe(c), "/portal/citas", "/portal", citas, usuarios);
        return "citas/form";
    }

    @PostMapping("/citas/guardar")
    public String guardar(@ModelAttribute("form") CitaForm form, @SessionAttribute("yo") SesionUsuario yo,
                          Model model, RedirectAttributes ra) {
        Cliente c = clientes.porUsuario(yo.getId());
        try {
            citas.guardar(form, yo.getId(), c.getId());
            ra.addFlashAttribute("ok", form.getCitaId() == null ? "¡Listo! Tu cita quedó agendada." : "Tu cita se reprogramó.");
            return "redirect:/portal";
        } catch (ReglaException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("campoError", e.getCampo());
            CitaController.llenar(model, form, mascotasDe(c), "/portal/citas", "/portal", citas, usuarios);
            return "citas/form";
        }
    }

    @GetMapping("/citas/{id}/cancelar")
    public String cancelarForm(@PathVariable Long id, @SessionAttribute("yo") SesionUsuario yo, Model model) {
        model.addAttribute("cita", citas.obtener(id, clientes.porUsuario(yo.getId()).getId()));
        model.addAttribute("base", "/portal/citas");
        model.addAttribute("volver", "/portal");
        return "citas/cancelar";
    }

    @PostMapping("/citas/{id}/cancelar")
    public String cancelar(@PathVariable Long id, @RequestParam(required = false) String motivo,
                           @SessionAttribute("yo") SesionUsuario yo, Model model, RedirectAttributes ra) {
        Long clienteId = clientes.porUsuario(yo.getId()).getId();
        try {
            citas.cancelar(id, motivo, clienteId);
            ra.addFlashAttribute("ok", "Tu cita se canceló.");
            return "redirect:/portal";
        } catch (ReglaException e) {
            model.addAttribute("cita", citas.obtener(id, clienteId));
            model.addAttribute("base", "/portal/citas");
            model.addAttribute("volver", "/portal");
            model.addAttribute("motivo", motivo);
            model.addAttribute("error", e.getMessage());
            model.addAttribute("campoError", e.getCampo());
            return "citas/cancelar";
        }
    }

    // ---------- Expediente y cartilla de su mascota (sin notas internas ni de corrección) ----------

    @GetMapping("/mascotas/{mascotaId}")
    public String expedienteMascota(@PathVariable Long mascotaId, @SessionAttribute("yo") SesionUsuario yo, Model model) {
        Cliente c = clientes.porUsuario(yo.getId());
        Mascota m = mascotas.findById(mascotaId)
                .filter(x -> x.getCliente().getId().equals(c.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        model.addAttribute("mascota", m);
        model.addAttribute("vacunaciones", vacunaciones.findByMascotaIdOrderByFechaAplicacionDescIdDesc(m.getId()));
        model.addAttribute("consultas", consultas.findByMascotaIdOrderByFechaDescIdDesc(m.getId(), PageRequest.of(0, 20)).getContent());
        return "portal/mascota";
    }

    // ---------- Descarga de PDF de receta (validando propiedad) ----------

    @GetMapping("/recetas/{id}/pdf")
    public ResponseEntity<byte[]> recetaPdf(@PathVariable Long id, @SessionAttribute("yo") SesionUsuario yo) {
        Cliente c = clientes.porUsuario(yo.getId());
        Receta r = recetas.obtener(id);
        if (!r.getConsulta().getMascota().getCliente().getId().equals(c.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.inline().filename(r.getFolio() + ".pdf").build());
        return ResponseEntity.ok().headers(headers).body(recetas.generarPdf(id));
    }

    // ---------- Tickets del cliente (lista, detalle y PDF, validando propiedad) ----------

    @GetMapping("/tickets")
    public String misTickets(@SessionAttribute("yo") SesionUsuario yo, Model model) {
        Cliente c = clientes.porUsuario(yo.getId());
        model.addAttribute("tickets", tickets.findByClienteIdOrderByCreadoEnDescIdDesc(c.getId()));
        return "portal/tickets";
    }

    @GetMapping("/tickets/{id}")
    public String verTicket(@PathVariable Long id, @SessionAttribute("yo") SesionUsuario yo, Model model) {
        Ticket t = ticketDelCliente(id, yo.getId());
        model.addAttribute("t", t);
        return "portal/ticket";
    }

    @GetMapping("/tickets/{id}/pdf")
    public ResponseEntity<byte[]> ticketPdf(@PathVariable Long id, @SessionAttribute("yo") SesionUsuario yo) {
        Ticket t = ticketDelCliente(id, yo.getId());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.inline().filename(t.getFolio() + ".pdf").build());
        return ResponseEntity.ok().headers(headers).body(caja.generarPdfTicket(t.getId()));
    }

    private Ticket ticketDelCliente(Long ticketId, Long usuarioId) {
        Cliente c = clientes.porUsuario(usuarioId);
        Ticket t = caja.obtenerTicket(ticketId);
        if (t.getCliente() == null || !t.getCliente().getId().equals(c.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return t;
    }

    private List<Mascota> mascotasDe(Cliente c) {
        return c.getMascotas().stream().filter(Mascota::isActivo).toList();
    }
}
