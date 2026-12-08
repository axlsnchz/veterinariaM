package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum EstadoTicket {
    PAGADO("Pagado"), CANCELADO("Cancelado");

    private final String texto;
}
