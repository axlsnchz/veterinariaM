package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EntradaForm {
    private Long productoId;
    private String cantidad;
    private String lote;
    /** Formato yyyy-MM-dd (input type="date"). */
    private String caducidad;
}