package mx.edu.utez.veterinariaM.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.io.Serializable;

/** Lo que se guarda en la sesión al iniciar sesión. */
@Getter
@AllArgsConstructor
public class SesionUsuario implements Serializable {
    private Long id;
    private String nombre;
    private Rol rol;

    public boolean es(String rol) {
        return this.rol.name().equals(rol);
    }
}
