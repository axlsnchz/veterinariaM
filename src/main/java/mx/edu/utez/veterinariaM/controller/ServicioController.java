package mx.edu.utez.veterinariaM.controller;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.Servicio;
import mx.edu.utez.veterinariaM.model.ServicioForm;
import mx.edu.utez.veterinariaM.model.SesionUsuario;
import mx.edu.utez.veterinariaM.service.ReglaException;
import mx.edu.utez.veterinariaM.service.ServicioService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 5.3 Catálogo de servicios (Configuración, solo ADMIN). */
@Controller
@RequestMapping("/servicios")
@RequiredArgsConstructor
public class ServicioController {
    private final ServicioService servicios;

    @GetMapping
    public String lista(Model model) {
        model.addAttribute("servicios", servicios.listar());
        return "servicios/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("form", new ServicioForm());
        return "servicios/form";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        Servicio s = servicios.obtener(id);
        ServicioForm f = new ServicioForm();
        f.setId(s.getId());
        f.setNombre(s.getNombre());
        f.setDuracionMin(String.valueOf(s.getDuracionMin()));
        f.setPrecio(s.getPrecio() == null ? "" : s.getPrecio().toPlainString());
        f.setAplicaIva(s.isAplicaIva());
        model.addAttribute("form", f);
        return "servicios/form";
    }

    @PostMapping("/guardar")
    public String guardar(@ModelAttribute("form") ServicioForm form, @SessionAttribute("yo") SesionUsuario yo,
                          Model model, RedirectAttributes ra) {
        boolean nuevo = form.getId() == null;
        try {
            Servicio s = servicios.guardar(form, yo.getId());
            ra.addFlashAttribute("ok", nuevo
                    ? "El servicio «" + s.getNombre() + "» quedó registrado."
                    : "Guardamos los cambios de «" + s.getNombre() + "». Los tickets anteriores conservan su precio.");
            return "redirect:/servicios";
        } catch (ReglaException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("campoError", e.getCampo());
            model.addAttribute("form", form);
            return "servicios/form";
        }
    }

    @PostMapping("/{id}/estado")
    public String estado(@PathVariable Long id, @SessionAttribute("yo") SesionUsuario yo, RedirectAttributes ra) {
        Servicio s = servicios.cambiarEstado(id, yo.getId());
        ra.addFlashAttribute("ok", "«" + s.getNombre() + "»" + (s.isActivo()
                ? " está activo y ya se puede agendar."
                : " quedó dado de baja: ya no aparece al agendar citas. Las citas existentes no cambian."));
        return "redirect:/servicios";
    }
}