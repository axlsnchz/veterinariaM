package mx.edu.utez.veterinariaM.controller;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.*;
import mx.edu.utez.veterinariaM.service.CitaService;
import mx.edu.utez.veterinariaM.service.ClienteService;
import mx.edu.utez.veterinariaM.service.ReglaException;
import mx.edu.utez.veterinariaM.service.UsuarioService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Controller
@RequestMapping("/citas")
@RequiredArgsConstructor
public class CitaController {
    private static final Locale ES = Locale.forLanguageTag("es-MX");

    private final CitaService citas;
    private final ClienteService clientes;
    private final UsuarioService usuarios;

    // ---------- 3.2 Agenda diaria / semanal ----------
    @GetMapping
    public String agenda(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                         @RequestParam(defaultValue = "dia") String vista,
                         @SessionAttribute("yo") SesionUsuario yo, Model model) {
        if (fecha == null) fecha = LocalDate.now();
        boolean semana = vista.equals("semana");
        LocalDate desde = semana ? fecha.with(DayOfWeek.MONDAY) : fecha;
        LocalDate hasta = semana ? desde.plusDays(6) : fecha;
        Long vetId = yo.getRol() == Rol.VETERINARIO ? yo.getId() : null; // el veterinario solo ve lo suyo

        DateTimeFormatter dia = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES);
        model.addAttribute("titulo", semana
                ? "Semana del " + desde.format(DateTimeFormatter.ofPattern("d 'de' MMMM", ES)) + " al " + hasta.format(dia)
                : fecha.format(dia));
        model.addAttribute("fecha", fecha);
        model.addAttribute("vista", semana ? "semana" : "dia");
        model.addAttribute("anterior", fecha.minusDays(semana ? 7 : 1));
        model.addAttribute("siguiente", fecha.plusDays(semana ? 7 : 1));
        model.addAttribute("citas", citas.agenda(desde, hasta, vetId));
        model.addAttribute("fila", citas.filaDeEspera(vetId));
        return "citas/agenda";
    }

    // ---------- 3.1 Agendar / 3.3 Reprogramar ----------
    @GetMapping({"/nueva", "/{id}/reprogramar"})
    public String formulario(@PathVariable(required = false) Long id, @ModelAttribute("form") CitaForm form, Model model) {
        if (id != null) {
            form.setCitaId(id);
            if (form.getMascotaId() == null) precargar(form, citas.obtener(id, null));
        } else {
            form.setCitaId(null); // una cita nueva nunca trae id (evita reprogramar por /citas/nueva?citaId=)
        }
        llenar(model, form, clientes.mascotasActivas(), "/citas", "/citas", citas, usuarios);
        return "citas/form";
    }

    @PostMapping("/guardar")
    public String guardar(@ModelAttribute("form") CitaForm form, @SessionAttribute("yo") SesionUsuario yo,
                          Model model, RedirectAttributes ra) {
        // El veterinario solo crea citas de seguimiento: no reprograma ni cancela (también lo bloquea AuthInterceptor)
        if (yo.getRol() == Rol.VETERINARIO && form.getCitaId() != null) {
            ra.addFlashAttribute("error", "El veterinario solo puede agendar citas nuevas. Para reprogramar, pide ayuda a Recepción.");
            return "redirect:/citas";
        }
        try {
            Cita c = citas.guardar(form, yo.getId(), null);
            ra.addFlashAttribute("ok", (form.getCitaId() == null ? "Cita agendada para " : "Cita reprogramada para ")
                    + c.getMascota().getNombre() + ". Avisamos al cliente por WhatsApp si lo aceptó.");
            return "redirect:/citas?fecha=" + c.getInicio().toLocalDate();
        } catch (ReglaException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("campoError", e.getCampo());
            llenar(model, form, clientes.mascotasActivas(), "/citas", "/citas", citas, usuarios);
            return "citas/form";
        }
    }

    // ---------- 3.3 Cancelar ----------
    @GetMapping("/{id}/cancelar")
    public String cancelarForm(@PathVariable Long id, Model model) {
        model.addAttribute("cita", citas.obtener(id, null));
        model.addAttribute("base", "/citas");
        model.addAttribute("volver", "/citas");
        return "citas/cancelar";
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, @RequestParam(required = false) String motivo, Model model, RedirectAttributes ra) {
        try {
            Cita c = citas.cancelar(id, motivo, null);
            ra.addFlashAttribute("ok", "Cita de " + c.getMascota().getNombre() + " cancelada; el horario quedó libre.");
            return "redirect:/citas?fecha=" + c.getInicio().toLocalDate();
        } catch (ReglaException e) {
            model.addAttribute("cita", citas.obtener(id, null));
            model.addAttribute("base", "/citas");
            model.addAttribute("volver", "/citas");
            model.addAttribute("motivo", motivo);
            model.addAttribute("error", e.getMessage());
            model.addAttribute("campoError", e.getCampo());
            return "citas/cancelar";
        }
    }

    // ---------- 3.2 / 3.4 Llegada, consulta, atendida, no asistió ----------
    @PostMapping("/{id}/estado")
    public String estado(@PathVariable Long id, @RequestParam EstadoCita estado,
                         @RequestParam(required = false) String fecha, @RequestParam(defaultValue = "dia") String vista,
                         @SessionAttribute("yo") SesionUsuario yo, RedirectAttributes ra) {
        try {
            Long vetId = yo.getRol() == Rol.VETERINARIO ? yo.getId() : null;
            Cita c = citas.cambiarEstado(id, estado, vetId);
            ra.addFlashAttribute("ok", c.getMascota().getNombre() + ": " + c.getEstado().getTexto().toLowerCase() + ".");
        } catch (ReglaException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/citas?vista=" + vista + (fecha == null ? "" : "&fecha=" + fecha);
    }

    // ---------- 3.4 Urgencias ----------
    @GetMapping("/urgencia")
    public String urgenciaForm(@ModelAttribute("form") CitaForm form, Model model) {
        llenarUrgencia(model);
        return "citas/urgencia";
    }

    @PostMapping("/urgencia")
    public String urgencia(@ModelAttribute("form") CitaForm form, @SessionAttribute("yo") SesionUsuario yo,
                           Model model, RedirectAttributes ra) {
        try {
            Cita c = citas.urgencia(form, yo.getId());
            ra.addFlashAttribute("ok", "Urgencia de " + c.getMascota().getNombre()
                    + " al inicio de la fila. Si otras citas se retrasan más de 30 minutos, avisamos a sus dueños.");
            return "redirect:/citas";
        } catch (ReglaException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("campoError", e.getCampo());
            llenarUrgencia(model);
            return "citas/urgencia";
        }
    }

    private void llenarUrgencia(Model model) {
        model.addAttribute("mascotas", clientes.mascotasActivas());
        model.addAttribute("servicios", citas.servicios());
        model.addAttribute("veterinarios", usuarios.veterinarios());
    }

    // ---------- apoyo compartido con el portal ----------
    static void precargar(CitaForm form, Cita c) {
        form.setMascotaId(c.getMascota().getId());
        form.setServicioId(c.getServicio().getId());
        form.setVetId(c.getVeterinario().getId());
        form.setFecha(c.getInicio().toLocalDate());
        form.setMotivo(c.getMotivo());
    }

    static void llenar(Model model, CitaForm form, List<Mascota> mascotas, String base, String volver,
                       CitaService citas, UsuarioService usuarios) {
        LocalDate hoy = LocalDate.now();
        model.addAttribute("base", base);
        model.addAttribute("volver", volver);
        model.addAttribute("mascotas", mascotas);
        model.addAttribute("servicios", citas.servicios());
        model.addAttribute("veterinarios", usuarios.veterinarios());
        model.addAttribute("hoy", hoy);
        model.addAttribute("maximo", hoy.plusDays(CitaService.DIAS_MAXIMOS));
        model.addAttribute("consultado", form.getVetId() != null && form.getServicioId() != null && form.getFecha() != null);
        model.addAttribute("domingo", form.getFecha() != null && form.getFecha().getDayOfWeek() == DayOfWeek.SUNDAY);
        model.addAttribute("horarios", citas.horariosLibres(form.getVetId(), form.getServicioId(), form.getFecha(), form.getCitaId()));
    }
}
