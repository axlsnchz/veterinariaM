package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CategoriaProducto {
    MEDICAMENTO("Medicamento", true), VACUNA("Vacuna", true), ALIMENTO("Alimento", false),
    ACCESORIO("Accesorio", false), HIGIENE("Higiene", false);

    private final String texto;
    /** Los medicamentos y las vacunas deben registrar caducidad al entrar. */
    private final boolean requiereCaducidad;
}