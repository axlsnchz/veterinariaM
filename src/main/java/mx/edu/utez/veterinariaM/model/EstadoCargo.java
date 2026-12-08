package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum EstadoCargo {
    PENDIENTE("Pendiente de cobro"), COBRADO("Cobrado");

    private final String texto;
}
