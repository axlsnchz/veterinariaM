package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.Setter;

/** Formulario de consulta; llega como texto para validar con mensajes claros. */
@Getter
@Setter
public class ConsultaForm {
    private Long citaId;
    private String peso;
    private String temperatura;
    private String frecuenciaCardiaca;
    private String frecuenciaRespiratoria;
    private String motivo;
    private String diagnostico;
    private String tratamiento;
    private String notasInternas;
}
