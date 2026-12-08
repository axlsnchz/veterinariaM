package mx.edu.utez.veterinariaM.controller;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.Rol;
import mx.edu.utez.veterinariaM.model.SesionUsuario;
import mx.edu.utez.veterinariaM.model.Usuario;
import mx.edu.utez.veterinariaM.service.ReglaException;
import mx.edu.utez.veterinariaM.service.UsuarioService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/usuarios")
@RequiredArgsConstructor
public class UsuarioController {
    private static final List<Rol> ROLES_PERSONAL = List.of(Rol.ADMIN, Rol.RECEPCIONISTA, Rol.VETERINARIO);
    private final UsuarioService usuarios;

    @GetMapping
    public String lista(@RequestParam(defaultValue = "") String q,
                        @RequestParam(required = false) Rol rol,
                        @RequestParam(required = false) Boolean activo,
                        @RequestParam(defaultValue = "0") int pagina, Model model) {
        model.addAttribute("pagina", usuarios.buscar(q, rol, activo, pagina));
        model.addAttribute("q", q);
        model.addAttribute("rol", rol);
        model.addAttribute("activo", activo);
        model.addAttribute("roles", ROLES_PERSONAL);
        return "usuarios/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("usuario", new Usuario());
        model.addAttribute("roles", ROLES_PERSONAL);
        return "usuarios/form";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("usuario", usuarios.obtener(id));
        model.addAttribute("roles", ROLES_PERSONAL);
        return "usuarios/form";
    }

    @PostMapping("/guardar")
    public String guardar(@ModelAttribute("usuario") Usuario datos, Model model, RedirectAttributes ra) {
        boolean nuevo = datos.getId() == null;
        try {
            Usuario u = usuarios.guardar(datos);
            ra.addFlashAttribute("ok", nuevo
                    ? u.getNombre() + " quedó registrado. Le enviamos un correo para crear su contraseña (el enlace dura 30 minutos)."
                    : "Guardamos los cambios de " + u.getNombre() + ".");
            return "redirect:/usuarios";
        } catch (ReglaException e) {
            if (!nuevo) datos.setCorreo(usuarios.obtener(datos.getId()).getCorreo());
            model.addAttribute("error", e.getMessage());
            model.addAttribute("campoError", e.getCampo());
            model.addAttribute("roles", ROLES_PERSONAL);
            return "usuarios/form";
        }
    }

    @PostMapping("/{id}/estado")
    public String estado(@PathVariable Long id, @SessionAttribute("yo") SesionUsuario yo, RedirectAttributes ra) {
        try {
            Usuario u = usuarios.cambiarEstado(id, yo.getId());
            ra.addFlashAttribute("ok", u.getNombre() + (u.isActivo() ? " está habilitado." : " está deshabilitado y ya no puede iniciar sesión."));
        } catch (ReglaException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/usuarios";
    }
}
