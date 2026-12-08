package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ResultadoLlamada {
    CONFIRMO("Confirmó"), REPROGRAMO("Reprogramó"), CANCELO("Canceló"), NO_CONTESTO("No contestó");

    private final String texto;
}
