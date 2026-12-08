package mx.edu.utez.veterinariaM.controller;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.EstadoRecordatorio;
import mx.edu.utez.veterinariaM.model.Recordatorio;
import mx.edu.utez.veterinariaM.model.ResultadoLlamada;
import mx.edu.utez.veterinariaM.model.SesionUsuario;
import mx.edu.utez.veterinariaM.service.RecordatorioService;
import mx.edu.utez.veterinariaM.service.ReglaException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Módulo 7: Recordatorios (ADMIN) y Seguimiento telefónico (RECEPCIONISTA). */
@Controller
@RequestMapping("/recordatorios")
@RequiredArgsConstructor
public class RecordatorioController {
    private final RecordatorioService recordatorios;

    // ---------- 7.1 Panel ADMIN ----------

    @GetMapping
    public String admin(@RequestParam(defaultValue = "0") int pagina, Model model) {
        model.addAttribute("pagina", recordatorios.listarTodos(pagina));
        return "recordatorios/admin";
    }

    @PostMapping("/ejecutar")
    public String ejecutar(RedirectAttributes ra) {
        int n = recordatorios.ejecutarAhora();
        ra.addFlashAttribute("ok", n == 0
                ? "No hubo nuevos recordatorios por enviar (citas en 24h o vacunas en 7 días con WhatsApp aceptado)."
                : "Se registraron " + n + (n == 1 ? " recordatorio nuevo." : " recordatorios nuevos."));
        return "redirect:/recordatorios";
    }

    @PostMapping("/{id}/simular")
    public String simular(@PathVariable Long id, @RequestParam EstadoRecordatorio estado, RedirectAttributes ra) {
        try {
            Recordatorio r = recordatorios.simularRespuesta(id, estado);
            ra.addFlashAttribute("ok", "Recordatorio #" + r.getId() + " marcado como " + r.getEstado().getTexto()
                    + (estado == EstadoRecordatorio.CONFIRMADO && r.getCita() != null ? " (la cita pasó a Confirmada)." : "."));
        } catch (ReglaException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/recordatorios";
    }

    // ---------- 7.2 Seguimiento RECEPCIONISTA ----------

    @GetMapping("/seguimiento")
    public String seguimiento(Model model) {
        model.addAttribute("pendientes", recordatorios.pendientesSeguimiento());
        model.addAttribute("resultados", ResultadoLlamada.values());
        return "recordatorios/seguimiento";
    }

    @PostMapping("/{id}/llamada")
    public String llamada(@PathVariable Long id, @RequestParam ResultadoLlamada resultado,
                          @RequestParam(required = false) String nota,
                          @SessionAttribute("yo") SesionUsuario yo, RedirectAttributes ra) {
        try {
            recordatorios.registrarLlamada(id, resultado, nota, yo.getId());
            ra.addFlashAttribute("ok", "Resultado de llamada guardado: " + resultado.getTexto() + ".");
        } catch (ReglaException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/recordatorios/seguimiento";
    }
}
