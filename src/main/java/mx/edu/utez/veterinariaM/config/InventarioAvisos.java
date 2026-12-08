package mx.edu.utez.veterinariaM.config;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.Rol;
import mx.edu.utez.veterinariaM.model.SesionUsuario;
import mx.edu.utez.veterinariaM.service.ProductoService;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.SessionAttribute;

/** Cuántos productos activos tienen bajo stock; la insignia del menú lo muestra al personal. */
@ControllerAdvice
@RequiredArgsConstructor
public class InventarioAvisos {
    private final ProductoService productos;

    @ModelAttribute("alertaBajoStock")
    public Long alertaBajoStock(@SessionAttribute(name = "yo", required = false) SesionUsuario yo) {
        if (yo == null || yo.getRol() == Rol.CLIENTE) return null;
        return productos.contarBajoStock();
    }
}