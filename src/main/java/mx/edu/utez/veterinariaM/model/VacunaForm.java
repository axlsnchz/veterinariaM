package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class VacunaForm {
    private Long consultaId;
    private String productoId;
    private String lote;
    /** yyyy-MM-dd */
    private String fechaAplicacion;
    /** yyyy-MM-dd; opcional. */
    private String proximaDosis;
}
