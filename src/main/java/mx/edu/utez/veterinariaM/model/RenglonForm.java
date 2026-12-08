package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.Setter;

/** Un renglón del formulario de receta. Si productoId viene vacío, "medicamento" es texto libre. */
@Getter
@Setter
public class RenglonForm {
    private String productoId;
    private String medicamento;
    private String dosis;
    private String frecuencia;
    private String duracion;
    private String indicaciones;

    public boolean isVacio() {
        return blank(productoId) && blank(medicamento) && blank(dosis) && blank(frecuencia) && blank(duracion) && blank(indicaciones);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
