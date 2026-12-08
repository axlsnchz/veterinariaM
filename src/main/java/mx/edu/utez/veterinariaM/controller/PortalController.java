package mx.edu.utez.veterinariaM.controller;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.*;
import mx.edu.utez.veterinariaM.service.CitaService;
import mx.edu.utez.veterinariaM.service.ClienteService;
import mx.edu.utez.veterinariaM.service.ReglaException;
import mx.edu.utez.veterinariaM.service.UsuarioService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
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

    private List<Mascota> mascotasDe(Cliente c) {
        return c.getMascotas().stream().filter(Mascota::isActivo).toList();
    }
}
