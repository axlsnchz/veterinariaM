package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum TipoRecordatorio {
    CITA_24H("Cita (24 h)"), VACUNA_7D("Vacuna / desparasitación (7 días)");

    private final String texto;
}
