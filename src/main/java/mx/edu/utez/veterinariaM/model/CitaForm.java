package mx.edu.utez.veterinariaM.model;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** Datos que llegan de los formularios de cita (agendar, reprogramar, urgencia). */
@Data
public class CitaForm {
    private Long citaId;
    private Long mascotaId;
    private Long servicioId;
    private Long vetId;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fecha;
    private String hora;
    private String motivo;
}
