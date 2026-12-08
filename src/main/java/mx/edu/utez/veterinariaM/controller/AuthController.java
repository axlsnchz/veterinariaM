package mx.edu.utez.veterinariaM.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.Rol;
import mx.edu.utez.veterinariaM.model.SesionUsuario;
import mx.edu.utez.veterinariaM.model.Usuario;
import mx.edu.utez.veterinariaM.service.ReglaException;
import mx.edu.utez.veterinariaM.service.UsuarioService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequiredArgsConstructor
public class AuthController {
    private final UsuarioService usuarios;

    /** Redirige según el rol. */
    @GetMapping("/")
    public String inicio(@SessionAttribute("yo") SesionUsuario yo) {
        return switch (yo.getRol()) {
            case ADMIN -> "redirect:/usuarios";
            case CLIENTE -> "redirect:/portal";
            default -> "redirect:/citas";
        };
    }

    @GetMapping("/login")
    public String login(HttpSession sesion) {
        return sesion.getAttribute("yo") != null ? "redirect:/" : "login";
    }

    @PostMapping("/login")
    public String entrar(@RequestParam String correo, @RequestParam String clave, HttpServletRequest req, Model model) {
        try {
            Usuario u = usuarios.login(correo, clave);
            req.getSession().invalidate(); // sesión nueva en cada inicio
            HttpSession sesion = req.getSession(true);
            sesion.setAttribute("yo", new SesionUsuario(u.getId(), u.getNombre(), u.getRol()));
            // Inactividad: 15 min clientes, 30 min personal
            sesion.setMaxInactiveInterval(u.getRol() == Rol.CLIENTE ? 15 * 60 : 30 * 60);
            return "redirect:/";
        } catch (ReglaException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("correo", correo);
            return "login";
        }
    }

    @PostMapping("/logout")
    public String salir(HttpSession sesion) {
        sesion.invalidate();
        return "redirect:/login?salida";
    }

    @GetMapping("/recuperar")
    public String recuperar() {
        return "recuperar";
    }

    @PostMapping("/recuperar")
    public String enviarEnlace(@RequestParam String correo, Model model) {
        usuarios.solicitarRestablecer(correo);
        model.addAttribute("enviado", true); // mismo mensaje exista o no el correo
        return "recuperar";
    }

    @GetMapping("/restablecer")
    public String restablecer(@RequestParam(required = false) String token, Model model) {
        try {
            usuarios.validarToken(token);
            model.addAttribute("token", token);
        } catch (ReglaException e) {
            model.addAttribute("invalido", e.getMessage());
        }
        return "restablecer";
    }

    @PostMapping("/restablecer")
    public String guardarClave(@RequestParam String token, @RequestParam String clave, @RequestParam String confirmacion, Model model) {
        try {
            usuarios.restablecer(token, clave, confirmacion);
            return "redirect:/login?clave";
        } catch (ReglaException e) {
            if (e.getCampo() == null) {
                model.addAttribute("invalido", e.getMessage());
            } else {
                model.addAttribute("token", token);
                model.addAttribute("error", e.getMessage());
                model.addAttribute("campoError", e.getCampo());
            }
            return "restablecer";
        }
    }
}
