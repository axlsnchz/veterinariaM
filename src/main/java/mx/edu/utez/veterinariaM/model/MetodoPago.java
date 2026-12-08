package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum MetodoPago {
    EFECTIVO("Efectivo"), TRANSFERENCIA("Transferencia"), TARJETA("Tarjeta");

    private final String texto;
}
