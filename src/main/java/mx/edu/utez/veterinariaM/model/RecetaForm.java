package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class RecetaForm {
    public static final int RENGLONES_VISIBLES = 5;

    private Long consultaId;
    private List<RenglonForm> renglones = new ArrayList<>();

    /** Completa con renglones en blanco hasta los que muestra el formulario. */
    public void rellenar() {
        while (renglones.size() < RENGLONES_VISIBLES) renglones.add(new RenglonForm());
    }
}
