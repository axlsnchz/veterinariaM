package mx.edu.utez.veterinariaM.controller;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.Cita;
import mx.edu.utez.veterinariaM.model.Consulta;
import mx.edu.utez.veterinariaM.model.ConsultaForm;
import mx.edu.utez.veterinariaM.model.SesionUsuario;
import mx.edu.utez.veterinariaM.service.ConsultaService;
import mx.edu.utez.veterinariaM.service.ReglaException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 4.2 Registro y consulta del detalle clínico y notas de corrección (solo VETERINARIO). No hay edición ni borrado. */
@Controller
@RequestMapping("/consultas")
@RequiredArgsConstructor
public class ConsultaController {
    private final ConsultaService consultas;

    @GetMapping("/nueva")
    public String nueva(@RequestParam Long citaId, @SessionAttribute("yo") SesionUsuario yo,
                        Model model, RedirectAttributes ra) {
        try {
            Cita c = consultas.validarCitaParaConsulta(citaId, yo.getId());
            ConsultaForm form = new ConsultaForm();
            form.setCitaId(c.getId());
            form.setMotivo(c.getMotivo());
            model.addAttribute("cita", c);
            model.addAttribute("form", form);
            model.addAttribute("rangoTemp", ConsultaService.rangoTemperaturaTexto(c.getMascota().getEspecie()));
            return "expediente/consulta-form";
        } catch (ReglaException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/citas";
        }
    }

    @PostMapping("/guardar")
    public String guardar(@ModelAttribute("form") ConsultaForm form, @SessionAttribute("yo") SesionUsuario yo,
                          Model model, RedirectAttributes ra) {
        try {
            Consulta c = consultas.registrar(form, yo.getId());
            String aviso = "Consulta registrada. La cita pasó a atendida y el servicio quedó pendiente de cobro.";
            if (c.isTemperaturaFueraDeRango()) {
                aviso += " Aviso: la temperatura (" + c.getTemperatura() + " °C) está fuera del rango de referencia ("
                        + ConsultaService.rangoTemperaturaTexto(c.getMascota().getEspecie()) + ").";
            }
            ra.addFlashAttribute("ok", aviso);
            return "redirect:/consultas/" + c.getId();
        } catch (ReglaException e) {
            if (form.getCitaId() == null) {
                ra.addFlashAttribute("error", e.getMessage());
                return "redirect:/citas";
            }
            try {
                Cita cita = consultas.validarCitaParaConsulta(form.getCitaId(), yo.getId());
                model.addAttribute("cita", cita);
                model.addAttribute("rangoTemp", ConsultaService.rangoTemperaturaTexto(cita.getMascota().getEspecie()));
                model.addAttribute("error", e.getMessage());
                model.addAttribute("campoError", e.getCampo());
                return "expediente/consulta-form";
            } catch (ReglaException e2) {
                ra.addFlashAttribute("error", e.getMessage());
                return "redirect:/citas";
            }
        }
    }

    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, @SessionAttribute("yo") SesionUsuario yo, Model model) {
        Consulta c = consultas.obtener(id);
        model.addAttribute("consulta", c);
        model.addAttribute("esAutor", c.getVeterinario().getId().equals(yo.getId()));
        model.addAttribute("puedeAgregarActos", consultas.puedeAgregarActos(c, yo.getId()));
        model.addAttribute("rangoTemp", ConsultaService.rangoTemperaturaTexto(c.getMascota().getEspecie()));
        return "expediente/consulta-detalle";
    }

    @PostMapping("/{id}/notas")
    public String agregarNota(@PathVariable Long id, @RequestParam(required = false) String texto,
                              @SessionAttribute("yo") SesionUsuario yo, RedirectAttributes ra) {
        try {
            consultas.agregarNota(id, texto, yo.getId());
            ra.addFlashAttribute("ok", "Nota de corrección agregada.");
        } catch (ReglaException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/consultas/" + id;
    }
}
