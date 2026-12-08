package mx.edu.utez.veterinariaM.controller;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.SesionUsuario;
import mx.edu.utez.veterinariaM.service.ExpedienteService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

/** 4.1 Consulta del expediente clínico (VETERINARIO ve todo; RECEPCIONISTA solo datos generales y cartilla). */
@Controller
@RequestMapping("/expediente")
@RequiredArgsConstructor
public class ExpedienteController {
    private final ExpedienteService expedientes;

    @GetMapping("/{mascotaId}")
    public String ver(@PathVariable Long mascotaId,
                      @RequestParam(defaultValue = "0") int pagina,
                      @SessionAttribute("yo") SesionUsuario yo, Model model) {
        model.addAttribute("exp", expedientes.cargar(mascotaId, yo.getRol(), pagina));
        return "expediente/expediente";
    }
}
