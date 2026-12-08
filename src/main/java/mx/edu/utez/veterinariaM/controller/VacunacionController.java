package mx.edu.utez.veterinariaM.controller;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.Consulta;
import mx.edu.utez.veterinariaM.model.SesionUsuario;
import mx.edu.utez.veterinariaM.model.VacunaForm;
import mx.edu.utez.veterinariaM.model.Vacunacion;
import mx.edu.utez.veterinariaM.service.ConsultaService;
import mx.edu.utez.veterinariaM.service.ReglaException;
import mx.edu.utez.veterinariaM.service.VacunacionService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

/** 4.4 Registro de vacunas y desparasitaciones (solo VETERINARIO). */
@Controller
@RequestMapping("/vacunas")
@RequiredArgsConstructor
public class VacunacionController {
    private final VacunacionService vacunaciones;
    private final ConsultaService consultas;

    @GetMapping("/nueva")
    public String nueva(@RequestParam Long consultaId, @SessionAttribute("yo") SesionUsuario yo,
                        Model model, RedirectAttributes ra) {
        Consulta c = consultas.obtener(consultaId);
        if (!consultas.puedeAgregarActos(c, yo.getId())) {
            ra.addFlashAttribute("error", "No puedes registrar aplicaciones para esta consulta.");
            return "redirect:/consultas/" + consultaId;
        }
        VacunaForm form = new VacunaForm();
        form.setConsultaId(consultaId);
        form.setFechaAplicacion(LocalDate.now().toString());
        model.addAttribute("consulta", c);
        model.addAttribute("form", form);
        model.addAttribute("productos", vacunaciones.productosAplicables());
        return "expediente/vacuna-form";
    }

    @PostMapping("/guardar")
    public String guardar(@ModelAttribute("form") VacunaForm form, @SessionAttribute("yo") SesionUsuario yo,
                          Model model, RedirectAttributes ra) {
        try {
            Vacunacion v = vacunaciones.registrar(form, yo.getId());
            ra.addFlashAttribute("ok", "Aplicación registrada: " + v.getNombreProducto()
                    + " (lote " + v.getLote() + "). Se agregó al cobro pendiente.");
            return "redirect:/consultas/" + v.getConsulta().getId();
        } catch (ReglaException e) {
            if (form.getConsultaId() == null) {
                ra.addFlashAttribute("error", e.getMessage());
                return "redirect:/citas";
            }
            model.addAttribute("consulta", consultas.obtener(form.getConsultaId()));
            model.addAttribute("form", form);
            model.addAttribute("productos", vacunaciones.productosAplicables());
            model.addAttribute("error", e.getMessage());
            model.addAttribute("campoError", e.getCampo());
            return "expediente/vacuna-form";
        }
    }
}
