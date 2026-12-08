package mx.edu.utez.veterinariaM.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Registro de cada recordatorio enviado (cita 24h o vacuna 7d) y su seguimiento telefónico. */
@Entity
@Getter
@Setter
@Table(indexes = @Index(columnList = "estado, fechaEnvio"))
public class Recordatorio {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private TipoRecordatorio tipo;

    @ManyToOne
    private Cita cita;

    @ManyToOne
    private Vacunacion vacunacion;

    @ManyToOne(optional = false)
    private Cliente cliente;

    @Column(nullable = false, length = 350)
    private String mensaje;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private EstadoRecordatorio estado = EstadoRecordatorio.ENVIADO;

    @Column(nullable = false)
    private LocalDateTime fechaEnvio = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(length = 15)
    private ResultadoLlamada resultadoLlamada;

    @Column(length = 250)
    private String notaLlamada;

    @ManyToOne
    private Usuario seguimientoPor;

    private LocalDateTime seguimientoEn;
}
