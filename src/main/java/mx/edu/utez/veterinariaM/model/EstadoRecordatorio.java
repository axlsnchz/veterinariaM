package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum EstadoRecordatorio {
    ENVIADO("Enviado"), FALLIDO("Fallido"), CONFIRMADO("Confirmado"), REPROGRAMAR("Reprogramar");

    private final String texto;
}
