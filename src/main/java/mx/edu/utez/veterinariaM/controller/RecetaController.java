package mx.edu.utez.veterinariaM.controller;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.Consulta;
import mx.edu.utez.veterinariaM.model.Receta;
import mx.edu.utez.veterinariaM.model.RecetaForm;
import mx.edu.utez.veterinariaM.model.SesionUsuario;
import mx.edu.utez.veterinariaM.service.ConsultaService;
import mx.edu.utez.veterinariaM.service.RecetaService;
import mx.edu.utez.veterinariaM.service.ReglaException;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 4.3 Receta digital y descarga de PDF (solo VETERINARIO). */
@Controller
@RequestMapping("/recetas")
@RequiredArgsConstructor
public class RecetaController {
    private final RecetaService recetas;
    private final ConsultaService consultas;

    @GetMapping("/nueva")
    public String nueva(@RequestParam Long consultaId, @SessionAttribute("yo") SesionUsuario yo,
                        Model model, RedirectAttributes ra) {
        Consulta c = consultas.obtener(consultaId);
        if (!consultas.puedeAgregarActos(c, yo.getId())) {
            ra.addFlashAttribute("error", "No puedes emitir recetas para esta consulta.");
            return "redirect:/consultas/" + consultaId;
        }
        RecetaForm form = new RecetaForm();
        form.setConsultaId(consultaId);
        form.rellenar();
        model.addAttribute("consulta", c);
        model.addAttribute("form", form);
        model.addAttribute("medicamentos", recetas.medicamentosActivos());
        return "expediente/receta-form";
    }

    @PostMapping("/guardar")
    public String guardar(@ModelAttribute("form") RecetaForm form, @SessionAttribute("yo") SesionUsuario yo,
                          Model model, RedirectAttributes ra) {
        try {
            Receta r = recetas.emitir(form, yo.getId());
            ra.addFlashAttribute("ok", "Receta " + r.getFolio() + " emitida. Ya puedes descargar el PDF.");
            return "redirect:/consultas/" + r.getConsulta().getId();
        } catch (ReglaException e) {
            if (form.getConsultaId() == null) {
                ra.addFlashAttribute("error", e.getMessage());
                return "redirect:/citas";
            }
            form.rellenar();
            model.addAttribute("consulta", consultas.obtener(form.getConsultaId()));
            model.addAttribute("form", form);
            model.addAttribute("medicamentos", recetas.medicamentosActivos());
            model.addAttribute("error", e.getMessage());
            return "expediente/receta-form";
        }
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        Receta r = recetas.obtener(id);
        byte[] bytes = recetas.generarPdf(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.inline().filename(r.getFolio() + ".pdf").build());
        return ResponseEntity.ok().headers(headers).body(bytes);
    }
}
