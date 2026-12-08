package mx.edu.utez.veterinariaM.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import mx.edu.utez.veterinariaM.model.SesionUsuario;
import mx.edu.utez.veterinariaM.service.ReglaException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Datos que todas las vistas necesitan y errores que se muestran como aviso. */
@ControllerAdvice
public class ModeloComun {

    @ModelAttribute("yo")
    public SesionUsuario yo(HttpSession sesion) {
        return (SesionUsuario) sesion.getAttribute("yo");
    }

    @ModelAttribute("ruta")
    public String ruta(HttpServletRequest req) {
        return req.getRequestURI();
    }

    @ExceptionHandler(ReglaException.class)
    public String regla(ReglaException e, RedirectAttributes ra) {
        ra.addFlashAttribute("error", e.getMessage());
        return "redirect:/";
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String archivoGrande(HttpServletRequest req, RedirectAttributes ra) {
        ra.addFlashAttribute("error", "La foto pesa más de 2 MB. Elige una más ligera.");
        String anterior = req.getHeader("Referer");
        return "redirect:" + (anterior == null ? "/" : anterior);
    }
}
