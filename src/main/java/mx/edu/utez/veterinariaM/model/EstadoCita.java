package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum EstadoCita {
    PENDIENTE("Pendiente"), CONFIRMADA("Confirmada"), EN_ESPERA("En espera"), EN_CONSULTA("En consulta"),
    ATENDIDA("Atendida"), CANCELADA("Cancelada"), NO_ASISTIO("No asistió");

    private final String texto;

    /** Todavía no llega el paciente: se puede reprogramar o cancelar. */
    public boolean esPendiente() {
        return this == PENDIENTE || this == CONFIRMADA;
    }

    /** Las canceladas y las faltas liberan el horario. */
    public boolean ocupaHorario() {
        return this != CANCELADA && this != NO_ASISTIO;
    }

    public boolean puedePasarA(EstadoCita nuevo) {
        return switch (this) {
            case PENDIENTE -> nuevo == CONFIRMADA || nuevo == EN_ESPERA || nuevo == NO_ASISTIO;
            case CONFIRMADA -> nuevo == EN_ESPERA || nuevo == NO_ASISTIO;
            case EN_ESPERA -> nuevo == EN_CONSULTA;
            case EN_CONSULTA -> nuevo == ATENDIDA;
            default -> false;
        };
    }

    /** Clase CSS: "en-espera", "no-asistio"... */
    public String getCss() {
        return name().toLowerCase().replace('_', '-');
    }
}
