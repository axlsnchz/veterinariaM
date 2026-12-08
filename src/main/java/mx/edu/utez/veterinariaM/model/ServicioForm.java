package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ServicioForm {
    private Long id;
    private String nombre;
    private String duracionMin;
    private String precio;
    private boolean aplicaIva = true;
}